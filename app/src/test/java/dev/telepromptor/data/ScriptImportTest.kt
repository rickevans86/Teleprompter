package dev.telepromptor.data

import dev.telepromptor.protocol.MAX_SCRIPT_BYTES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.charset.CharacterCodingException

class ScriptImportTest {
    @Test
    fun importsMarkdownWithFilenameAsTitle() {
        val imported = readScript("\uFEFF# Hello\n\nCafé".byteInputStream(), "Take one.md")
        assertEquals(ImportedScript("Take one", "# Hello\n\nCafé"), imported)
    }

    @Test
    fun readsBomMarkedUtf16() {
        val imported = readScript("Hello there".byteInputStream(Charsets.UTF_16), null)
        assertEquals(ImportedScript("Imported script", "Hello there"), imported)
    }

    @Test
    fun rejectsBinaryBlankAndTooLargeImports() {
        assertThrows(CharacterCodingException::class.java) {
            readScript(byteArrayOf(0xFE.toByte()).inputStream(), "binary.txt")
        }
        assertThrows(ScriptImportException::class.java) { importedScript("   ", null) }
        assertThrows(ScriptImportException::class.java) { importedScript("hello\u0000world", null) }
        assertThrows(ScriptImportException::class.java) { readScript(ByteArray(MAX_SCRIPT_BYTES + 1).inputStream(), null) }
    }
}
