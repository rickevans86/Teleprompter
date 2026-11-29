package dev.telepromptor.ui.settings

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import dev.telepromptor.BuildConfig
import dev.telepromptor.ui.AdaptiveColumns
import dev.telepromptor.ui.AppPage
import dev.telepromptor.ui.PageCard
import dev.telepromptor.ui.PageHeading
import dev.telepromptor.ui.QrCodeImage
import dev.telepromptor.update.LATEST_APK_DOWNLOAD
import dev.telepromptor.update.LATEST_RELEASE_PAGE
import dev.telepromptor.update.UpdateState

internal fun updateButtonLabel(state: UpdateState): String =
    when (state) {
        UpdateState.Checking -> "Checking…"
        is UpdateState.Available -> "Update ready — tap to install"
        is UpdateState.NeedPermission -> "Continue installing"
        UpdateState.Downloading -> "Downloading…"
        is UpdateState.Installing -> "Install again"
        UpdateState.Idle, UpdateState.UpToDate, is UpdateState.Failed -> "Check for updates"
    }

internal fun updateMessage(state: UpdateState): String? =
    when (state) {
        UpdateState.UpToDate -> "You have the latest version."
        is UpdateState.Available -> "Version ${state.tag} is available."
        is UpdateState.NeedPermission ->
            "Allow Teleprompter to install apps on the screen that opened, come back, then tap Continue installing."
        is UpdateState.Installing -> "Follow the Android installer prompts."
        is UpdateState.Failed -> "Update failed: ${state.reason}"
        UpdateState.Idle, UpdateState.Checking, UpdateState.Downloading -> null
    }

@Composable
fun SettingsScreen(
    back: () -> Unit,
    update: UpdateState,
    onUpdate: () -> Unit,
) {
    val browser = LocalUriHandler.current
    var browserMissing by remember { mutableStateOf(false) }
    val busy = update == UpdateState.Checking || update == UpdateState.Downloading

    AppPage(maxWidth = 792.dp) {
        PageHeading("Settings", back)
        AdaptiveColumns(
            first = {
                PageCard("App updates") {
                    Text("Installed version ${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onUpdate, enabled = !busy) { Text(updateButtonLabel(update)) }
                    updateMessage(update)?.let {
                        val colors = MaterialTheme.colorScheme
                        val color = if (update is UpdateState.Failed) colors.error else colors.onSurface
                        Text(it, color = color)
                    }
                    TextButton(
                        onClick = {
                            browserMissing =
                                try {
                                    browser.openUri(LATEST_RELEASE_PAGE)
                                    false
                                } catch (_: ActivityNotFoundException) {
                                    true
                                } catch (_: IllegalArgumentException) {
                                    true
                                }
                        },
                    ) { Text("View release notes") }
                    if (browserMissing) Text("A browser is required to open GitHub.", color = MaterialTheme.colorScheme.error)
                }
            },
            second = {
                PageCard("Download on another device") {
                    Text("Scan to download the latest APK.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    QrCodeImage(
                        LATEST_APK_DOWNLOAD,
                        "Latest Teleprompter APK download QR code",
                        Modifier.size(200.dp).align(Alignment.CenterHorizontally),
                    )
                }
            },
        )
    }
}
