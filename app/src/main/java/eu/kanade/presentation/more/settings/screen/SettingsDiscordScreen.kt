package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.util.fastMap
import eu.kanade.domain.connection.service.ConnectionPreferences
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.TriStateListDialog
import eu.kanade.tachiyomi.data.connection.discord.DiscordRPCService
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import mihon.app.di.appGraph
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.Cancel
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.TextButton
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Serializable
data object SettingsDiscordScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.connection_discord

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val navigator = LocalNavigator.current
        val connectionPreferences = remember { context.appGraph.connectionPreferences }
        val connectionManager = remember { context.appGraph.connectionManager }
        val enableDRPCPref = connectionPreferences.enableDiscordRPC
        val showOnlyWhenReadingPref = connectionPreferences.discordShowOnlyWhenReading
        val discordRPCStatus = connectionPreferences.discordRPCStatus

        val enableDRPC by enableDRPCPref.collectAsState()

        var dialog by remember { mutableStateOf<Any?>(null) }
        dialog?.run {
            when (this) {
                is LogoutConnectionDialog -> {
                    ConnectionLogoutDialog(
                        connection = connection,
                        onDismissRequest = {
                            dialog = null
                            enableDRPCPref.set(false)
                            DiscordRPCService.stop(context, delay = 0L)
                            navigator.pop()
                        },
                    )
                }
            }
        }

        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.connection_discord),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = enableDRPCPref,
                        title = stringResource(MR.strings.pref_enable_discord_rpc),
                        onValueChanged = { enabled ->
                            if (enabled) {
                                DiscordRPCService.start(context)
                            } else {
                                DiscordRPCService.stop(context, delay = 0L)
                            }
                            true
                        },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showOnlyWhenReadingPref,
                        title = stringResource(MR.strings.pref_discord_show_only_when_reading),
                        subtitle = stringResource(MR.strings.pref_discord_show_only_when_reading_summary),
                        visible = enableDRPC,
                        onValueChanged = { enabled ->
                            DiscordRPCService.discordScope.launch {
                                DiscordRPCService.setScreen(
                                    context = context,
                                    discordScreen = DiscordRPCService.lastUsedScreen,
                                    onlyWhenReading = enabled,
                                )
                            }
                            true
                        },
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = discordRPCStatus,
                        title = stringResource(MR.strings.pref_discord_status),
                        entries = persistentMapOf(
                            -1 to stringResource(MR.strings.pref_discord_dnd),
                            0 to stringResource(MR.strings.pref_discord_idle),
                            1 to stringResource(MR.strings.pref_discord_online),
                        ),
                        visible = enableDRPC,
                        onValueChanged = {
                            context.toast(MR.strings.requires_app_restart)
                            true
                        },
                    ),
                ),
            ),
            getRPCIncognitoGroup(
                connectionPreferences = connectionPreferences,
                enabled = enableDRPC,
            ),
            getCustomizationGroup(
                connectionPreferences = connectionPreferences,
                enabled = enableDRPC,
            ),
            Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.logout),
                onClick = { dialog = LogoutConnectionDialog(connectionManager.discord) },
            ),
        )
    }

    @Composable
    private fun getRPCIncognitoGroup(
        connectionPreferences: ConnectionPreferences,
        enabled: Boolean,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val getCategories = remember { context.appGraph.getCategories }
        val allCategories by getCategories.subscribe().collectAsState(
            initial = runBlocking { getCategories.await() },
        )

        val discordRPCIncognitoPref = connectionPreferences.discordRPCIncognito
        val discordRPCIncognitoCategoriesPref = connectionPreferences.discordRPCIncognitoCategories

        val includedCategories by discordRPCIncognitoCategoriesPref.collectAsState()
        var showCategoriesDialog by rememberSaveable { mutableStateOf(false) }
        if (showCategoriesDialog) {
            TriStateListDialog(
                title = stringResource(MR.strings.categories),
                message = stringResource(MR.strings.pref_discord_incognito_categories_details),
                items = allCategories,
                initialChecked = includedCategories.mapNotNull { id -> allCategories.find { it.id.toString() == id } },
                initialInversed = emptyList(),
                itemLabel = { it.visualName },
                onDismissRequest = { showCategoriesDialog = false },
                onValueChanged = { newIncluded, _ ->
                    discordRPCIncognitoCategoriesPref.set(
                        newIncluded.fastMap { it.id.toString() }.toSet(),
                    )
                    showCategoriesDialog = false
                },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.categories),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = discordRPCIncognitoPref,
                    title = stringResource(MR.strings.pref_discord_incognito),
                    subtitle = stringResource(MR.strings.pref_discord_incognito_summary),
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.categories),
                    subtitle = getCategoriesLabel(
                        allCategories = allCategories,
                        included = includedCategories,
                        excluded = emptySet(),
                    ),
                    onClick = { showCategoriesDialog = true },
                ),
                Preference.PreferenceItem.InfoPreference(
                    stringResource(MR.strings.pref_discord_incognito_categories_details),
                ),
            ),
            visible = enabled,
        )
    }

    @Composable
    private fun getCustomizationGroup(
        connectionPreferences: ConnectionPreferences,
        enabled: Boolean,
    ): Preference.PreferenceGroup {
        val customMessagePref = connectionPreferences.discordCustomMessage
        val showProgressPref = connectionPreferences.discordShowProgress
        val showChapterTitlePref = connectionPreferences.discordShowChapterTitle
        val showTimestampPref = connectionPreferences.discordShowTimestamp
        val showButtonsPref = connectionPreferences.discordShowButtons
        val showDownloadButtonPref = connectionPreferences.discordShowDownloadButton

        val showProgress by showProgressPref.collectAsState()
        val showButtons by showButtonsPref.collectAsState()

        var showCustomMessageDialog by rememberSaveable { mutableStateOf(false) }
        var tempCustomMessage by rememberSaveable { mutableStateOf(customMessagePref.get()) }

        if (showCustomMessageDialog) {
            AlertDialog(
                onDismissRequest = {
                    showCustomMessageDialog = false
                    tempCustomMessage = customMessagePref.get()
                },
                title = { Text(stringResource(MR.strings.pref_discord_custom_message)) },
                text = {
                    Column {
                        OutlinedTextField(
                            value = tempCustomMessage,
                            onValueChange = { tempCustomMessage = it },
                            label = { Text(stringResource(MR.strings.pref_discord_custom_message_label)) },
                            modifier = Modifier.fillMaxWidth(),
                            trailingIcon = {
                                IconButton(onClick = { tempCustomMessage = "" }) {
                                    Icon(imageVector = MaterialSymbols.RoundedFilled.Cancel, contentDescription = null)
                                }
                            },
                            singleLine = true,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            customMessagePref.set(tempCustomMessage)
                            showCustomMessageDialog = false
                        },
                    ) {
                        Text(stringResource(MR.strings.action_ok))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showCustomMessageDialog = false
                            tempCustomMessage = customMessagePref.get()
                        },
                    ) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_discord_customization),
            visible = enabled,
            preferenceItems = listOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_discord_custom_message),
                    subtitle = stringResource(MR.strings.pref_discord_custom_message_summary),
                    onClick = { showCustomMessageDialog = true },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = showProgressPref,
                    title = stringResource(MR.strings.pref_discord_show_progress),
                    subtitle = stringResource(MR.strings.pref_discord_show_progress_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = showChapterTitlePref,
                    title = stringResource(MR.strings.pref_discord_show_chapter_title),
                    subtitle = stringResource(MR.strings.pref_discord_show_chapter_title_summary),
                    visible = showProgress,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = showTimestampPref,
                    title = stringResource(MR.strings.pref_discord_show_timestamp),
                    subtitle = stringResource(MR.strings.pref_discord_show_timestamp_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = showButtonsPref,
                    title = stringResource(MR.strings.pref_discord_show_buttons),
                    subtitle = stringResource(MR.strings.pref_discord_show_buttons_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = showDownloadButtonPref,
                    title = stringResource(MR.strings.pref_discord_show_download_button),
                    subtitle = stringResource(MR.strings.pref_discord_show_download_button_summary),
                    visible = showButtons,
                ),
            ),
        )
    }
}
