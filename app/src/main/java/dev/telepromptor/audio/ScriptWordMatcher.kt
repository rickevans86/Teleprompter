package dev.telepromptor.audio

import java.util.Locale
import kotlin.math.abs

/** Maps a high-confidence transcript suffix to a UTF-16 offset in the original script. */
internal class ScriptWordMatcher(
    script: String,
) {
    private data class Word(
        val value: String,
        val offset: Int,
    )

    private val words = tokens(script).toList()
    private val occurrences = words.indices.groupBy { words[it].value }

    fun match(
        transcript: String,
        currentOffset: Int,
    ): Int? {
        val spoken =
            tokens(transcript)
                .map(Word::value)
                .filterNot { it in fillers }
                .toList()
                .takeLast(6)
        val last = spoken.lastOrNull() ?: return null
        val currentWord = words.binarySearchBy(currentOffset, selector = Word::offset).let { if (it < 0) -it - 2 else it }
        var best: Int? = null
        var length = 0
        for (index in occurrences[last].orEmpty()) {
            val matched = matchingSuffix(spoken, index)
            val near = abs(index - currentWord) <= 24
            val threshold = if (near) minOf(3, words.size) else 4
            if (matched < threshold) continue
            if (matched > length) {
                best = index
                length = matched
            } else if (matched == length) {
                best = null
            }
        }
        return best?.let { words[it].offset }?.takeIf { it != currentOffset }
    }

    private fun matchingSuffix(
        spoken: List<String>,
        end: Int,
    ): Int {
        var length = 0
        while (length < spoken.size && end >= length && spoken[spoken.lastIndex - length] == words[end - length].value) {
            length++
        }
        return length
    }

    private companion object {
        val wordPattern = Regex("[\\p{L}\\p{N}]+(?:['’][\\p{L}\\p{N}]+)*")
        val directions = Regex("\\[[^\\[\\]\\r\\n]*]")
        val fillers = setOf("um", "uh", "erm")

        fun tokens(text: String): Sequence<Word> {
            // Mask directions with equal-length spaces so script offsets still refer to the original text.
            val masked = directions.replace(text) { " ".repeat(it.value.length) }
            return wordPattern.findAll(masked).map {
                Word(it.value.lowercase(Locale.ROOT).replace('’', '\''), it.range.first)
            }
        }
    }
}
