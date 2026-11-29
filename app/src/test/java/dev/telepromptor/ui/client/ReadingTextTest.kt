package dev.telepromptor.ui.client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingTextTest {
    @Test
    fun skipsEmptyAndWhitespaceOnlyLinesWithMixedLineEndings() {
        val reading = ReadingText("\r\n  First  \r\n \t\rSecond\n\u00a0\nThird\r\n")
        assertEquals("  First  \nSecond\nThird", reading.text)
    }

    @Test
    fun mapsSpeechAnchorsAfterBlankLinesUsingUtf16Offsets() {
        val script = "\n🏁 Start\r\n \r\nKeep moving\n\nFinish."
        val reading = ReadingText(script)
        for (word in listOf("🏁", "Start", "moving", "Finish")) {
            assertEquals(reading.text.indexOf(word), reading.displayOffset(script.indexOf(word)))
        }
        assertNull(reading.displayOffset(script.indexOf(" \r\n")))
        assertNull(reading.displayOffset(script.length))
    }

    @Test
    fun handlesAnEmptyReadingDisplay() {
        val reading = ReadingText(" \n\t\r\n")
        assertEquals("", reading.text)
        assertNull(reading.displayOffset(0))
    }
}
