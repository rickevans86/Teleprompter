package dev.telepromptor.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.BarcodeEncoder

private const val QR_SIZE = 384

internal fun qrMatrix(value: String) = QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, QR_SIZE, QR_SIZE)

@Composable
internal fun QrCodeImage(
    value: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(value) { BarcodeEncoder().createBitmap(qrMatrix(value)).asImageBitmap() }
    Image(bitmap, contentDescription = description, modifier = modifier)
}
