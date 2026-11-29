package dev.telepromptor.connection

import dev.telepromptor.protocol.MAX_WIRE_BYTES
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

internal fun InputStream.readWireLine(): String? {
    val line = ByteArrayOutputStream()
    while (true) {
        when (val byte = read()) {
            -1 -> return null
            10 -> return line.toString(Charsets.UTF_8.name())
            else -> {
                if (line.size() >= MAX_WIRE_BYTES) throw IOException("Message too large")
                line.write(byte)
            }
        }
    }
}
