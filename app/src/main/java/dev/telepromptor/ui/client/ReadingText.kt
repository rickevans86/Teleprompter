package dev.telepromptor.ui.client

/** Keeps script offsets stable when blank lines are omitted from the reading display. */
internal class ReadingText(
    val source: String,
) {
    private data class Line(
        val sourceStart: Int,
        val displayStart: Int,
        val length: Int,
    )

    private val lines = mutableListOf<Line>()
    val text =
        buildString {
            for (match in lineContent.findAll(source)) {
                val content = match.value
                if (content.isBlank()) continue
                if (lines.isNotEmpty()) append('\n')
                lines.add(Line(match.range.first, length, content.length))
                append(content)
            }
        }

    fun displayOffset(sourceOffset: Int): Int? {
        val index = lines.binarySearchBy(sourceOffset) { it.sourceStart }
        val line = lines.getOrNull(if (index >= 0) index else -index - 2) ?: return null
        val column = sourceOffset - line.sourceStart
        return (line.displayStart + column).takeIf { column < line.length }
    }

    private companion object {
        val lineContent = Regex("[^\\r\\n]+")
    }
}
