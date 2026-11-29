package dev.telepromptor.data

import dev.telepromptor.protocol.MAX_SCRIPT_BYTES
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer

internal data class ImportedScript(
    val title: String,
    val text: String,
)

internal class ScriptImportException(
    message: String,
) : IllegalArgumentException(message)

internal fun readScript(
    stream: InputStream,
    name: String?,
): ImportedScript {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = stream.read(buffer)
        if (count == -1) break
        if (bytes.size() + count > MAX_SCRIPT_BYTES) throw ScriptImportException("Script exceeds the 2 MB limit.")
        bytes.write(buffer, 0, count)
    }
    return with(bytes.toByteArray()) {
        val charset =
            if (startsWithBom(0xFF, 0xFE) || startsWithBom(0xFE, 0xFF)) Charsets.UTF_16 else Charsets.UTF_8
        val text = charset.newDecoder().decode(ByteBuffer.wrap(this)).toString()
        importedScript(text, name?.substringBeforeLast('.'))
    }
}

internal fun importedScript(
    text: String,
    title: String?,
): ImportedScript {
    val body = text.removePrefix("\uFEFF")
    if (body.isBlank() || '\u0000' in body) throw ScriptImportException("Choose a TXT or Markdown file with readable text.")
    if (body.encodeToByteArray().size > MAX_SCRIPT_BYTES) throw ScriptImportException("Script exceeds the 2 MB limit.")
    return ImportedScript(
        title
            .orEmpty()
            .trim()
            .take(200)
            .ifBlank { "Imported script" },
        body,
    )
}

private fun ByteArray.startsWithBom(
    first: Int,
    second: Int,
): Boolean = size >= 2 && this[0] == first.toByte() && this[1] == second.toByte()
