package dev.telepromptor.ui.client

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import dev.telepromptor.wifi.wifiAccess

@Composable
internal fun ClientConnectionChoices(
    connection: ClientConnection,
    back: () -> Unit,
    bluetooth: () -> Unit,
    scan: (String) -> Unit,
) {
    var error by remember { mutableStateOf<String?>(null) }
    val scanner =
        rememberLauncherForActivityResult(ScanContract()) { result ->
            result.contents?.let(scan)
        }
    val launch =
        wifiAccess(
            onAllowed = {
                error = null
                val options =
                    ScanOptions()
                        .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        .setPrompt("Scan the QR code on the Telepromptor host")
                        .setBeepEnabled(false)
                        .setOrientationLocked(false)
                runCatching { scanner.launch(options) }
                    .onFailure { error = "Could not open the QR scanner on this device." }
            },
            onDenied = { error = "Allow local network access in Android Settings to connect over Wi-Fi." },
        )
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TextButton(back) { Text("Back") }
        Text("Connect to a host", style = MaterialTheme.typography.headlineMedium)
        Text("Use the same Wi-Fi network or hotspot as the host, then scan its code.")
        Button(onClick = launch, enabled = !connection.connecting) { Text("Scan Wi-Fi QR code") }
        OutlinedButton(bluetooth, enabled = !connection.connecting) { Text("Use Bluetooth") }
        connection.status?.let { Text(it) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
