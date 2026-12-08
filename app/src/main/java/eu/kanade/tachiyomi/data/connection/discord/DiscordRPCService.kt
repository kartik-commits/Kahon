package eu.kanade.tachiyomi.data.connection.discord

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.compose.ui.util.fastAny
import androidx.core.app.ServiceCompat
import dev.zacsweers.metro.Inject
import eu.kanade.domain.connection.service.ConnectionPreferences
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.connection.ConnectionManager
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.notificationBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import logcat.LogPriority
import mihon.app.di.AppGraph
import mihon.app.di.appGraph
import mihon.core.metro.metroGraph
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.model.Category.Companion.UNCATEGORIZED_ID
import tachiyomi.i18n.MR
import kotlin.math.ceil
import kotlin.math.floor
import mihon.icons.materialsymbols.R as MaterialSymbolsR

class DiscordRPCService : Service() {

    private val graph: AppGraph by lazy { metroGraph() }

    @Inject private lateinit var connectionManager: ConnectionManager

    @Inject private lateinit var connectionPreferences: ConnectionPreferences

    override fun onCreate() {
        graph.inject(this)
        super.onCreate()

        val token = connectionPreferences.connectionToken(connectionManager.discord).get()
        if (token.isBlank()) {
            connectionPreferences.enableDiscordRPC.set(false)
            stopSelf()
            return
        }

        val status = when (connectionPreferences.discordRPCStatus.get()) {
            -1 -> "dnd"
            0 -> "idle"
            else -> "online"
        }

        try {
            rpc = DiscordRPC(token, status)
            if (!connectionPreferences.discordShowOnlyWhenReading.get()) {
                discordScope.launch(Dispatchers.IO) {
                    try {
                        setScreen(this@DiscordRPCService)
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Failed to set initial screen" }
                        stopSelf()
                    }
                }
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to initialize discord rpc" }
            connectionPreferences.enableDiscordRPC.set(false)
            stopSelf()
        }
    }

    override fun onDestroy() {
        NotificationReceiver.dismissNotification(this, Notifications.ID_DISCORD_RPC)
        rpc?.closeRPC()
        rpc = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val token = connectionPreferences.connectionToken(connectionManager.discord).get()
        if (!connectionPreferences.enableDiscordRPC.get() || token.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        notification(this)

        when (intent?.action) {
            ACTION_RESTART -> restartRPC()
        }

        return START_STICKY
    }

    private fun restartRPC() {
        try {
            rpc?.closeRPC()
            rpc = null

            val token = connectionPreferences.connectionToken(connectionManager.discord).get()
            if (token.isBlank()) {
                stopSelf()
                return
            }

            val status = when (connectionPreferences.discordRPCStatus.get()) {
                -1 -> "dnd"
                0 -> "idle"
                else -> "online"
            }

            rpc = DiscordRPC(token, status)
            if (!connectionPreferences.discordShowOnlyWhenReading.get()) {
                discordScope.launch(Dispatchers.IO) {
                    setScreen(this@DiscordRPCService)
                }
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to restart discord rpc" }
            stopSelf()
        }
    }

    private val notificationBitmap by lazy {
        BitmapFactory.decodeResource(this.resources, R.mipmap.ic_launcher)
    }

    private fun notification(context: Context) {
        val stopIntent = NotificationReceiver.stopDiscordRPCService(context)
        val builder = context.notificationBuilder(Notifications.CHANNEL_DISCORD_RPC) {
            setLargeIcon(notificationBitmap)
            setSmallIcon(R.drawable.ic_launcher_foreground)
            setContentText(context.stringResource(MR.strings.pref_discord_rpc))
            setContentTitle(context.stringResource(MR.strings.app_name))
            addAction(
                MaterialSymbolsR.drawable.rounded_close,
                context.stringResource(MR.strings.action_stop),
                stopIntent,
            )
            setAutoCancel(false)
            setOngoing(true)
            setUsesChronometer(true)
        }

        ServiceCompat.startForeground(
            this,
            Notifications.ID_DISCORD_RPC,
            builder.build(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
    }

    companion object {

        private var rpc: DiscordRPC? = null
        private val handler = Handler(Looper.getMainLooper())
        private val job = SupervisorJob()
        internal val discordScope = CoroutineScope(Dispatchers.IO + job)

        private const val ACTION_RESTART = "${BuildConfig.APPLICATION_ID}.DISCORD_RPC_RESTART"

        fun start(context: Context) {
            val connectionManager = context.appGraph.connectionManager
            val connectionPreferences = context.appGraph.connectionPreferences

            handler.removeCallbacksAndMessages(null)
            val token = connectionPreferences.connectionToken(connectionManager.discord).get()
            if (connectionPreferences.enableDiscordRPC.get()) {
                if (token.isBlank()) {
                    connectionPreferences.enableDiscordRPC.set(false)
                } else if (rpc == null) {
                    since = System.currentTimeMillis()
                    context.startForegroundService(Intent(context, DiscordRPCService::class.java))
                }
            } else {
                stop(context, delay = 0L)
            }
        }

        fun stop(context: Context, delay: Long = 30000L) {
            handler.removeCallbacksAndMessages(null)
            if (delay > 0) {
                handler.postDelayed(
                    {
                        try {
                            context.stopService(Intent(context, DiscordRPCService::class.java))
                        } catch (e: Exception) {
                            logcat(LogPriority.ERROR, e) { "Failed to stop discord rpc service" }
                        }
                    },
                    delay,
                )
            } else {
                try {
                    context.stopService(Intent(context, DiscordRPCService::class.java))
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) { "Failed to stop discord rpc service" }
                }
            }
        }

        fun restart(context: Context) {
            val connectionManager = context.appGraph.connectionManager
            val connectionPreferences = context.appGraph.connectionPreferences

            val token = connectionPreferences.connectionToken(connectionManager.discord).get()
            if (connectionPreferences.enableDiscordRPC.get() && token.isNotBlank()) {
                val restartIntent = Intent(context, DiscordRPCService::class.java).apply {
                    action = ACTION_RESTART
                }
                try {
                    context.startForegroundService(restartIntent)
                } catch (_: Exception) {
                    stop(context, 0L)
                    handler.postDelayed({ start(context) }, 1000L)
                }
            } else if (token.isBlank()) {
                connectionPreferences.enableDiscordRPC.set(false)
            }
        }

        @Volatile
        private var isInReader = false

        private var since = 0L

        internal var lastUsedScreen = DiscordScreen.APP
            set(value) {
                if (value !in listOf(DiscordScreen.READER, DiscordScreen.WEBVIEW)) {
                    field = value
                }
            }

        private const val MP_PREFIX = "mp:"
        private const val EXTERNAL_PREFIX = "external/"
        private val json = Json {
            encodeDefaults = true
            allowStructuredMapKeys = true
            ignoreUnknownKeys = true
        }

        internal suspend fun setScreen(
            context: Context,
            discordScreen: DiscordScreen = lastUsedScreen,
            readerData: ReaderData = ReaderData(),
            onlyWhenReading: Boolean? = null,
        ) {
            handler.removeCallbacksAndMessages(null)
            if (discordScreen != DiscordScreen.READER) {
                isInReader = false
            }
            lastUsedScreen = discordScreen

            val currentRpc = rpc ?: return
            val hideWhenNotReading = onlyWhenReading
                ?: context.appGraph.connectionPreferences.discordShowOnlyWhenReading.get()
            if (discordScreen != DiscordScreen.READER && hideWhenNotReading) {
                currentRpc.clearRPC()
                return
            }

            updateDiscordRPC(context, readerData, discordScreen)
        }

        private suspend fun updateDiscordRPC(
            context: Context,
            readerData: ReaderData,
            discordScreen: DiscordScreen,
            sinceTime: Long = since,
        ) {
            val connectionPreferences = context.appGraph.connectionPreferences
            val appName = context.stringResource(MR.strings.app_name)

            val customMessage = connectionPreferences.discordCustomMessage.get()
            val showProgress = connectionPreferences.discordShowProgress.get()
            val showTimestamp = connectionPreferences.discordShowTimestamp.get()
            val showButtons = connectionPreferences.discordShowButtons.get()
            val showDownloadButton = connectionPreferences.discordShowDownloadButton.get()

            val name = readerData.mangaTitle ?: appName
            val details = when {
                customMessage.isNotBlank() -> customMessage
                else -> context.stringResource(discordScreen.details)
            }

            val state = when {
                !showProgress -> null
                readerData.chapterNumber != null -> readerData.chapterNumber
                else -> context.stringResource(discordScreen.text)
            }

            val imageUrl = readerData.thumbnailUrl ?: discordScreen.imageUrl

            val timestamps = if (showTimestamp) {
                DiscordActivity.Timestamps(
                    start = readerData.startTimestamp ?: since,
                )
            } else {
                null
            }

            val buttons = if (showButtons && showDownloadButton) {
                listOf(DOWNLOAD_BUTTON_LABEL)
            } else {
                null
            }

            val metadata = buttons?.let {
                DiscordActivity.Metadata(
                    buttonUrls = listOf(DOWNLOAD_BUTTON_URL),
                )
            }

            rpc!!.updateRPC(
                activity = DiscordActivity(
                    name = name,
                    details = details,
                    state = state,
                    type = 0,
                    timestamps = timestamps,
                    assets = DiscordActivity.Assets(
                        largeImage = "$MP_PREFIX$imageUrl",
                    ),
                    buttons = buttons,
                    metadata = metadata,
                ),
                since = sinceTime,
            )
        }

        internal suspend fun setReaderActivity(
            context: Context,
            readerData: ReaderData = ReaderData(),
        ) {
            val currentRpc = rpc ?: return
            if (readerData.mangaId == null) return

            isInReader = true

            try {
                val categories = getCategories(context, readerData.mangaId)
                val discordIncognito = isIncognito(context, categories, readerData.incognitoMode)
                if (discordIncognito) {
                    currentRpc.clearRPC()
                    return
                }

                val mangaTitle = readerData.mangaTitle
                val chapterLabel = getFormattedChapter(context, readerData, false)
                val startTime = readerData.startTimestamp ?: System.currentTimeMillis()

                withContext(Dispatchers.IO) {
                    val rpcExternalAsset = getRPCExternalAsset(context)
                    val mangaThumbnail =
                        getDiscordThumbnail(rpcExternalAsset, readerData.thumbnailUrl, false)

                    if (!isInReader) return@withContext

                    setScreen(
                        context = context,
                        discordScreen = DiscordScreen.READER,
                        readerData = ReaderData(
                            mangaTitle = mangaTitle,
                            chapterNumber = chapterLabel,
                            thumbnailUrl = mangaThumbnail,
                            startTimestamp = startTime,
                        ),
                    )
                }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Error setting reader activity" }
            }
        }

        private suspend fun getCategories(context: Context, id: Long): List<String> {
            return context.appGraph.getCategories
                .await(id)
                .map { it.id.toString() }
                .ifEmpty { listOf(UNCATEGORIZED_ID.toString()) }
        }

        private fun isIncognito(context: Context, categories: List<String>, incognitoMode: Boolean): Boolean {
            val connectionPreferences = context.appGraph.connectionPreferences
            val discordIncognitoMode = connectionPreferences.discordRPCIncognito.get()
            val incognitoCategories = connectionPreferences.discordRPCIncognitoCategories.get()
            val incognitoCategory = categories.fastAny { it in incognitoCategories }
            return discordIncognitoMode || incognitoMode || incognitoCategory
        }

        private fun getFormattedChapter(
            context: Context,
            readerData: ReaderData,
            discordIncognito: Boolean,
        ): String? {
            if (discordIncognito) return null
            val connectionPreferences = context.appGraph.connectionPreferences
            if (connectionPreferences.discordShowChapterTitle.get() && !readerData.chapterTitle.isNullOrBlank()) {
                return readerData.chapterTitle
            }
            return readerData.chapterNumber?.let {
                val parsed = it.toDoubleOrNull()
                if (parsed != null && ceil(parsed) == floor(parsed)) {
                    "Chapter ${parsed.toInt()}"
                } else {
                    "Chapter $it"
                }
            }
        }

        private suspend fun getRPCExternalAsset(context: Context): DiscordRPCExternalAsset {
            val connectionManager = context.appGraph.connectionManager
            val networkService = context.appGraph.networkHelper
            val connectionPreferences = context.appGraph.connectionPreferences
            return DiscordRPCExternalAsset(
                applicationId = RICH_PRESENCE_APPLICATION_ID,
                token = connectionPreferences.connectionToken(connectionManager.discord).get(),
                client = networkService.client,
                json = json,
            )
        }

        private suspend fun getDiscordThumbnail(
            discordRpcExternalAsset: DiscordRPCExternalAsset,
            thumbnailUrl: String?,
            incognito: Boolean,
        ): String? {
            if (incognito || thumbnailUrl == null) return null

            return try {
                discordRpcExternalAsset.getDiscordUri(thumbnailUrl)
                    ?.takeIf { !it.contains("external/Not Found") }
                    ?.substringAfter("\"id\": \"")
                    ?.substringBefore("\"}")
                    ?.split(EXTERNAL_PREFIX)
                    ?.getOrNull(1)
                    ?.let { "$EXTERNAL_PREFIX$it" }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Error getting Discord URI" }
                null
            }
        }
    }
}
