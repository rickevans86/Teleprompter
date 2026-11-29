package dev.telepromptor.ui

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import dev.telepromptor.update.LATEST_APK_DOWNLOAD
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadQrTest {
    @Test
    fun qrDecodesToTheStableLatestApkUrl() {
        val matrix = qrMatrix(LATEST_APK_DOWNLOAD)
        val pixels =
            IntArray(matrix.width * matrix.height) { index ->
                if (matrix[index % matrix.width, index / matrix.width]) 0xff000000.toInt() else 0xffffffff.toInt()
            }
        val image = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(matrix.width, matrix.height, pixels)))
        assertEquals(
            "https://github.com/rickevans86/Teleprompter/releases/latest/download/Telepromptor.apk",
            QRCodeReader().decode(image).text,
        )
    }
}
