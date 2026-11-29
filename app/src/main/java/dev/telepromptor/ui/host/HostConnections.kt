package dev.telepromptor.ui.host

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.telepromptor.connection.LiveSession
import dev.telepromptor.service.HostService
import dev.telepromptor.ui.AppPage
import dev.telepromptor.ui.PageCard
import dev.telepromptor.ui.PageHeading
import dev.telepromptor.ui.QrCodeImage
import dev.telepromptor.wifi.wifiAccess

@Composable
internal fun HostConnections(
    live: LiveSession,
    back: () -> Unit,
) {
    val context = LocalContext.current
    val hosting by live.wifi.hosting.collectAsStateWithLifecycle()
    val view by live.session.view.collectAsStateWithLifecycle()
    var error by remember { mutableStateOf<String?>(null) }
    val start =
        wifiAccess(
            onAllowed = {
                error = null
                val intent = Intent(context, HostService::class.java)
                runCatching { ContextCompat.startForegroundService(context, intent) }
                    .onFailure { error = "Could not start Wi-Fi sharing. Check permissions and try again." }
            },
            onDenied = { error = "Allow local network access in Android Settings to share over Wi-Fi." },
        )
    AppPage {
        PageHeading("Client connections", back)
        PageCard("Share over Wi-Fi") {
            Text("Connect both devices to the same Wi-Fi network or hotspot.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            val code = hosting.code
            if (code == null) {
                Button(onClick = start, modifier = Modifier.fillMaxWidth()) { Text("Show Wi-Fi QR code") }
            } else {
                QrCodeImage(code, "Wi-Fi pairing QR code", Modifier.size(228.dp).align(Alignment.CenterHorizontally))
                Text(
                    "On the other device, choose CLIENT and scan this code. Share it only with people who can see your script.",
                )
                hosting.endpoint?.let { Text("Wi-Fi listening at $it", style = MaterialTheme.typography.bodySmall) }
                TextButton(onClick = live.wifi::stopListening) { Text("Stop Wi-Fi sharing") }
            }
            hosting.status?.let { Text(it) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        PageCard("Connected devices") {
            Text("${view.peers.size} of 3 clients connected", color = MaterialTheme.colorScheme.onSurfaceVariant)
            view.peers.forEach { (id, name) ->
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f))
                    TextButton({ live.session.disconnect(id) }) { Text("Disconnect") }
                }
            }
        }
    }
}
