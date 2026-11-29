package dev.telepromptor.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.telepromptor.R
import dev.telepromptor.ui.AdaptiveColumns
import dev.telepromptor.ui.AppPage
import dev.telepromptor.update.UpdateState

@Composable
fun HomeScreen(
    host: () -> Unit,
    client: () -> Unit,
    settings: () -> Unit,
    update: UpdateState = UpdateState.Idle,
    onUpdate: () -> Unit = {},
    dismissUpdate: () -> Unit = {},
) {
    AppPage(maxWidth = 792.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(settings) { Text("Settings") }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(
                    painterResource(R.drawable.ic_telepromptor_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(72.dp).background(colorResource(R.color.telepromptor_ink), RoundedCornerShape(20.dp)),
                )
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            }
        }
        UpdateBanner(update, onUpdate, dismissUpdate)
        AdaptiveColumns(
            first = {
                RoleCard("HOST", "Write a script and control playback", true, host)
            },
            second = {
                RoleCard("CLIENT", "Scan a Wi-Fi QR code to display a script", false, client)
            },
        )
    }
}

@Composable
private fun RoleCard(
    title: String,
    detail: String,
    primary: Boolean,
    action: () -> Unit,
) {
    val color = MaterialTheme.colorScheme
    Card(
        onClick = action,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors =
            CardDefaults.cardColors(
                containerColor = if (primary) color.primaryContainer else color.secondaryContainer,
                contentColor = if (primary) color.onPrimaryContainer else color.onSecondaryContainer,
            ),
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun UpdateBanner(
    update: UpdateState,
    onUpdate: () -> Unit,
    dismiss: () -> Unit,
) {
    val message =
        when (update) {
            is UpdateState.Available -> "Update available: ${update.tag}"
            is UpdateState.NeedPermission -> "Allow installs on the screen that opened, then continue."
            UpdateState.Downloading -> "Downloading the update…"
            is UpdateState.Installing -> "Follow the Android installer prompts."
            else -> return
        }
    val action =
        when (update) {
            is UpdateState.Available -> "Install"
            is UpdateState.NeedPermission -> "Continue"
            is UpdateState.Installing -> "Install again"
            else -> null
        }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message)
            if (action != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onUpdate) { Text(action) }
                    TextButton(dismiss) { Text("Later") }
                }
            }
        }
    }
}
