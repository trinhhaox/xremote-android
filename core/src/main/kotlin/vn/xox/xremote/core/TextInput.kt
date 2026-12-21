package vn.xox.xremote.core

import java.text.BreakIterator

/** User-perceived characters (grapheme clusters), so edits and chunks never cut a character in two. */
internal fun graphemes(text: String): List<String> {
    if (text.isEmpty()) return emptyList()
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    val result = ArrayList<String>()
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
        result.add(text.substring(start, end))
        start = end
        end = iterator.next()
    }
    return result
}

public object TextChunks {
    public const val MAXIMUM_LENGTH: Int = 1024

    /**
     * Pieces of at most [limit] UTF-16 units that never cut a character in two. A single cluster longer than the
     * limit is split between code points, never inside a surrogate pair.
     */
    public fun split(text: String, limit: Int = MAXIMUM_LENGTH): List<String> {
        require(limit >= 2) { "limit must fit one surrogate pair" }
        val chunks = ArrayList<String>()
        val current = StringBuilder()
        for (cluster in graphemes(text)) {
            for (piece in pieces(cluster, limit)) {
                if (current.length + piece.length > limit && current.isNotEmpty()) {
                    chunks.add(current.toString())
                    current.setLength(0)
                }
                current.append(piece)
            }
        }
        if (current.isNotEmpty()) chunks.add(current.toString())
        return chunks
    }

    private fun pieces(cluster: String, limit: Int): List<String> {
        if (cluster.length <= limit) return listOf(cluster)
        val result = ArrayList<String>()
        var start = 0
        while (start < cluster.length) {
            var end = minOf(start + limit, cluster.length)
            if (end < cluster.length && Character.isLowSurrogate(cluster[end])) end--
            result.add(cluster.substring(start, end))
            start = end
        }
        return result
    }
}

/** What changed in a text field: erase [deleteCount] characters, then type [insertion]. */
public data class TextEdit(val deleteCount: Int, val insertion: String) {
    public companion object {
        public fun between(old: String, new: String): TextEdit {
            val before = graphemes(old)
            val after = graphemes(new)
            val common = before.zip(after).takeWhile { (a, b) -> a == b }.size
            return TextEdit(before.size - common, after.drop(common).joinToString(""))
        }
    }
}

/** Linux hosts ignore text messages, so plain characters become key strokes and everything else is pasted. */
public sealed interface LinuxTextStep {
    public data class Keys(val strokes: List<KeyStroke>) : LinuxTextStep

    public data class Paste(val text: String) : LinuxTextStep

    public companion object {
        public fun plan(text: String): List<LinuxTextStep> {
            val steps = ArrayList<LinuxTextStep>()
            for (cluster in graphemes(text)) {
                val stroke = if (cluster.length == 1) KeyCode.stroke(cluster[0]) else null
                val last = steps.lastOrNull()
                when {
                    stroke != null && last is Keys -> steps[steps.lastIndex] = Keys(last.strokes + stroke)
                    stroke != null -> steps.add(Keys(listOf(stroke)))
                    last is Paste -> steps[steps.lastIndex] = Paste(last.text + cluster)
                    else -> steps.add(Paste(cluster))
                }
            }
            return steps
        }
    }
}
