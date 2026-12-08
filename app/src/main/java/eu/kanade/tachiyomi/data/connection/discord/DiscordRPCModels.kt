package eu.kanade.tachiyomi.data.connection.discord

import dev.icerock.moko.resources.StringResource
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import tachiyomi.i18n.MR

const val RICH_PRESENCE_TAG = "discord_rpc"

const val RICH_PRESENCE_APPLICATION_ID = "952899285983326208"

const val DOWNLOAD_BUTTON_LABEL = "Download"
const val DOWNLOAD_BUTTON_URL = "https://github.com/AmanoTeam/Kahon"

@Serializable
data class DiscordActivity(
    @SerialName("application_id")
    val applicationId: String? = RICH_PRESENCE_APPLICATION_ID,
    val name: String? = null,
    val details: String? = null,
    val state: String? = null,
    val type: Int? = null,
    val timestamps: Timestamps? = null,
    val assets: Assets? = null,
    val buttons: List<String>? = null,
    val metadata: Metadata? = null,
) {
    @Serializable
    data class Assets(
        @SerialName("large_image")
        val largeImage: String? = null,
        @SerialName("large_text")
        val largeText: String? = null,
        @SerialName("small_image")
        val smallImage: String? = null,
        @SerialName("small_text")
        val smallText: String? = null,
    )

    @Serializable
    data class Metadata(
        @SerialName("button_urls")
        val buttonUrls: List<String>,
    )

    @Serializable
    data class Timestamps(
        val start: Long? = null,
        val end: Long? = null,
        val stop: Long? = null,
    )
}

@Serializable
data class Presence(
    val activities: List<DiscordActivity> = listOf(),
    val afk: Boolean = true,
    val since: Long? = null,
    val status: String? = null,
) {
    @Serializable
    data class Response(
        val op: Long,
        val d: Presence,
    )
}

@Serializable
data class Identity(
    val token: String,
    val properties: Properties,
    val compress: Boolean,
    val intents: Long,
) {

    @Serializable
    data class Response(
        val op: Long,
        val d: Identity,
    )

    @Serializable
    data class Properties(
        @SerialName("\$os")
        val os: String,

        @SerialName("\$browser")
        val browser: String,

        @SerialName("\$device")
        val device: String,
    )
}

@Serializable
data class Res(
    val t: String?,
    val s: Int?,
    val op: Int,
    val d: JsonElement,
)

enum class OpCode(val value: Int) {
    DISPATCH(0),
    HEARTBEAT(1),
    IDENTIFY(2),
    PRESENCE_UPDATE(3),
    VOICE_STATE(4),
    RESUME(6),
    RECONNECT(7),
    REQUEST_GUILD_MEMBERS(8),
    INVALID_SESSION(9),
    HELLO(10),
    HEARTBEAT_ACK(11),
    UNKNOWN(-1),
}

data class ReaderData(
    val incognitoMode: Boolean = false,
    val mangaId: Long? = null,
    val mangaTitle: String? = null,
    val chapterTitle: String? = null,
    val chapterNumber: String? = null,
    val thumbnailUrl: String? = null,
    val startTimestamp: Long? = null,
)

enum class DiscordScreen(val text: StringResource, val details: StringResource, val imageUrl: String) {
    APP(MR.strings.app_name, MR.strings.discord_browsing, APP_IMAGE_URL),
    LIBRARY(MR.strings.label_library, MR.strings.discord_browsing, LIBRARY_IMAGE_URL),
    UPDATES(MR.strings.label_recent_updates, MR.strings.discord_scrolling, UPDATES_IMAGE_URL),
    HISTORY(MR.strings.label_recent_manga, MR.strings.discord_scrolling, HISTORY_IMAGE_URL),
    BROWSE(MR.strings.browse, MR.strings.discord_browsing, BROWSE_IMAGE_URL),
    MORE(MR.strings.label_settings, MR.strings.discord_messing, MORE_IMAGE_URL),
    WEBVIEW(MR.strings.action_web_view, MR.strings.discord_browsing, WEBVIEW_IMAGE_URL),
    READER(MR.strings.pref_category_reader, MR.strings.discord_reading, READER_IMAGE_URL),
}

private const val APP_IMAGE_URL = "emojis/1247521756898398269.webp?quality=lossless"
private const val LIBRARY_IMAGE_URL = "emojis/1247521758966317158.webp?quality=lossless"
private const val UPDATES_IMAGE_URL = "emojis/1247521763571794030.webp?quality=lossless"
private const val HISTORY_IMAGE_URL = "emojis/1247521754264506378.webp?quality=lossless"
private const val BROWSE_IMAGE_URL = "emojis/1247521751575826493.webp?quality=lossless"
private const val MORE_IMAGE_URL = "emojis/1247521761025851472.webp?quality=lossless"
private const val WEBVIEW_IMAGE_URL = "emojis/1247521768533524573.webp?quality=lossless"
private const val READER_IMAGE_URL = "emojis/1247521765857693698.webp?quality=lossless"
