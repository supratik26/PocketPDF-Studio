package app.pocketpdf.core

/** Pure helpers for page lists, so they can be unit-tested on the JVM. */
object PageRanges {

    /**
     * Parses text such as "1-3, 5, 8-" into inclusive 1-based ranges.
     * Returns null when the text is empty, malformed or outside 1..[total].
     */
    fun parse(text: String, total: Int): List<IntRange>? {
        if (total <= 0) return null
        val parts = text.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val out = ArrayList<IntRange>()
        for (part in parts) {
            val dash = part.indexOf('-')
            if (dash < 0) {
                val n = part.toIntOrNull() ?: return null
                if (n < 1 || n > total) return null
                out.add(n..n)
            } else {
                val a = part.substring(0, dash).trim()
                val b = part.substring(dash + 1).trim()
                val start = if (a.isEmpty()) 1 else (a.toIntOrNull() ?: return null)
                val end = if (b.isEmpty()) total else (b.toIntOrNull() ?: return null)
                if (start < 1 || end > total || start > end) return null
                out.add(start..end)
            }
        }
        return out
    }

    /** Expands ranges to zero-based page indexes, in the order they were written. */
    fun indexes(ranges: List<IntRange>): List<Int> = ranges.flatMap { r -> r.map { it - 1 } }

    /** Returns a copy of [list] with the item at [from] moved to position [to]. */
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices || to !in list.indices || from == to) return list
        val copy = list.toMutableList()
        val item = copy.removeAt(from)
        copy.add(to, item)
        return copy
    }
}
