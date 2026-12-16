package blbl.cat3399.feature.player

internal data class SubtitleLine(val startMs: Long, val endMs: Long, val text: String)

// A snapshot at each boundary also supports backward seeks and overlapping captions.
internal class SubtitleTimeline(lines: List<SubtitleLine>) {
    private val times: LongArray
    private val captions: List<String>

    init {
        val events = sortedMapOf<Long, MutableList<Pair<Int, Boolean>>>()
        lines.forEachIndexed { i, line ->
            if (line.startMs >= 0 && line.endMs > line.startMs && line.text.isNotBlank()) {
                events.getOrPut(line.startMs) { mutableListOf() }.add(i to true)
                events.getOrPut(line.endMs) { mutableListOf() }.add(i to false)
            }
        }
        times = events.keys.toLongArray()
        val active = linkedSetOf<Int>()
        captions = events.values.map { changes ->
            for ((id, start) in changes) {
                if (start) active.add(id) else active.remove(id)
            }
            active.joinToString("\n") { lines[it].text }
        }
    }

    fun textAt(positionMs: Long): String {
        val index = times.binarySearch(positionMs)
        return captions.getOrNull(if (index >= 0) index else -index - 2).orEmpty()
    }
}
