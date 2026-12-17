package blbl.cat3399.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class DirectSeekTest {
    @Test
    fun directStepsClampAtBothEnds() {
        assertEquals(0L, directSeekTarget(2000, 5000, -1, 30000))
        assertEquals(30000L, directSeekTarget(28000, 5000, 1, 30000))
        assertEquals(15000L, directSeekTarget(10000, 5000, 1, 0))
    }

    @Test
    fun repeatedStepsUsePreviousTarget() {
        val next = directSeekTarget(10000, 5000, 1, 30000)
        assertEquals(20000L, directSeekTarget(next, 5000, 1, 30000))
        assertEquals(10000L, directSeekTarget(next, 5000, -1, 30000))
    }
}
