package blbl.cat3399.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleTimelineTest {
    @Test fun handlesOverlapsBoundariesAndBackwardSeeks() {
        val timeline = SubtitleTimeline(listOf(
            SubtitleLine(200, 400, "B"),
            SubtitleLine(100, 300, "A"),
            SubtitleLine(400, 500, "C"),
            SubtitleLine(100, 95, "invalid"),
        ))
        assertEquals("", timeline.textAt(99))
        assertEquals("A", timeline.textAt(100))
        assertEquals("A\nB", timeline.textAt(250))
        assertEquals("B", timeline.textAt(300))
        assertEquals("C", timeline.textAt(400))
        assertEquals("", timeline.textAt(500))
        assertEquals("A", timeline.textAt(150))
    }
}
