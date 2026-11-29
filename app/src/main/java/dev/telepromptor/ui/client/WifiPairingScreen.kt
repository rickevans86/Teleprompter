package dev.telepromptor.ui.client

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import dev.telepromptor.ui.AppPage
import dev.telepromptor.ui.PageCard
import dev.telepromptor.ui.PageHeading
import dev.telepromptor.wifi.wifiAccess

@Composable
internal fun WifiPairingScreen(
    connection: ClientConnection,
    back: () -> Unit,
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
                        .setPrompt("Scan the QR code on the Teleprompter host")
                        .setBeepEnabled(false)
                        .setOrientationLocked(false)
                runCatching { scanner.launch(options) }
                    .onFailure { error = "Could not open the QR scanner on this device." }
            },
            onDenied = { error = "Allow local network access in Android Settings to connect over Wi-Fi." },
        )
    AppPage {
        PageHeading("Connect to a host", back)
        PageCard("Wi-Fi pairing") {
            Text(
                "Join the same Wi-Fi network or hotspot, then scan the code on the host.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = launch, modifier = Modifier.fillMaxWidth(), enabled = !connection.connecting) {
                Text("Scan Wi-Fi QR code")
            }
            connection.status?.let { Text(it) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
