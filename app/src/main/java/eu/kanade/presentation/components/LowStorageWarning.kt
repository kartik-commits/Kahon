package eu.kanade.presentation.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import eu.kanade.tachiyomi.util.storage.DiskUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.LocalTopBarBanner
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.time.Duration.Companion.seconds

@Stable
class LowStorageWarningState internal constructor(
    val showBanner: Boolean,
    val showDialog: Boolean,
    val onBannerClick: () -> Unit,
    val onDialogDismiss: () -> Unit,
    val onDontShowAgain: () -> Unit,
)

@Composable
fun rememberLowStorageWarningState(
    dontShowAgainPreference: Preference<Boolean>,
    enabled: Boolean = true,
): LowStorageWarningState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val dismissedForever by dontShowAgainPreference.collectAsState()
    var isLowStorage by rememberSaveable { mutableStateOf(false) }
    var showDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(lifecycle, enabled) {
        if (!enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val availableSpace = withContext(Dispatchers.IO) {
                    DiskUtil.getAvailableStorageSpace(context.filesDir)
                }
                isLowStorage = availableSpace < LOW_STORAGE_WARNING_THRESHOLD_BYTES
                showDialog = showDialog && isLowStorage

                delay(STORAGE_CHECK_INTERVAL)
            }
        }
    }

    val showWarning = enabled && !dismissedForever
    return LowStorageWarningState(
        showBanner = showWarning && isLowStorage,
        showDialog = showWarning && showDialog,
        onBannerClick = { showDialog = true },
        onDialogDismiss = { showDialog = false },
        onDontShowAgain = { dontShowAgainPreference.set(true) },
    )
}

@Composable
fun LowStorageWarningBannerProvider(
    state: LowStorageWarningState,
    content: @Composable () -> Unit,
) {
    val banner: (@Composable () -> Unit)? = if (state.showBanner) {
        {
            WarningBanner(
                textRes = MR.strings.low_storage_warning_banner,
                modifier = Modifier.clickable(onClick = state.onBannerClick),
            )
        }
    } else {
        null
    }
    CompositionLocalProvider(LocalTopBarBanner provides banner, content = content)
}

@Composable
fun LowStorageWarningDialog(state: LowStorageWarningState) {
    if (!state.showDialog) return

    val context = LocalContext.current
    var dontShowAgain by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = state.onDialogDismiss,
        title = {
            Text(text = stringResource(MR.strings.low_storage_warning_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(MR.strings.low_storage_warning_message))
                LabeledCheckbox(
                    label = stringResource(MR.strings.low_storage_warning_dont_show_again),
                    checked = dontShowAgain,
                    onCheckedChange = { dontShowAgain = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    state.onDialogDismiss()
                    context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                },
            ) {
                Text(text = stringResource(MR.strings.action_open_storage_settings))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (dontShowAgain) {
                        state.onDontShowAgain()
                    }
                    state.onDialogDismiss()
                },
            ) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

private const val LOW_STORAGE_WARNING_THRESHOLD_BYTES = 1536L * 1024 * 1024
private val STORAGE_CHECK_INTERVAL = 30.seconds
