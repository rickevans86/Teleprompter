package dev.telepromptor.ui.host

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.telepromptor.connection.LiveSession
import dev.telepromptor.service.HostService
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
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TextButton(back) { Text("Back") }
        Text("Client connections", style = MaterialTheme.typography.headlineMedium)
        Text("Connect both devices to the same Wi-Fi network or hotspot.")
        val code = hosting.code
        if (code == null) {
            Button(onClick = start) { Text("Show Wi-Fi QR code") }
        } else {
            hosting.endpoint?.let { Text("Wi-Fi listening at $it") }
            QrCodeImage(code, "Wi-Fi pairing QR code", Modifier.size(240.dp))
            Text("On the other device, choose CLIENT and scan this code. Share it only with people who can see your script.")
            TextButton(onClick = live.wifi::stopListening) { Text("Stop Wi-Fi sharing") }
        }
        hosting.status?.let { Text(it) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("${view.peers.size} of 3 clients connected")
        view.peers.forEach { (id, name) ->
            Row {
                Text(name, Modifier.weight(1f).padding(top = 12.dp))
                TextButton({ live.session.disconnect(id) }) { Text("Disconnect") }
            }
        }
    }
}
