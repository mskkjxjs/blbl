package blbl.cat3399.feature.player

import blbl.cat3399.core.prefs.AppPrefs
import org.junit.Assert.assertEquals
import org.junit.Test

class DirectSeekTest {
    @Test
    fun oldSpeedModeBecomesIndependentBoostWithNormalScrub() {
        for (old in listOf(null, "speed")) {
            assertEquals(true, AppPrefs.legacyRightKeyBoost(old))
            assertEquals("scrub", AppPrefs.normalizeSeekMode(old))
        }
        for (old in listOf("scrub", "scrub_fixed_time", "direct")) {
            assertEquals(false, AppPrefs.legacyRightKeyBoost(old))
            assertEquals(old, AppPrefs.normalizeSeekMode(old))
        }
    }

    @Test
    fun onlyFullscreenRightHoldCanOverrideSeeking() {
        assertEquals(true, shouldBoostOnHold(1, timelineFocused = false, enabled = true))
        assertEquals(false, shouldBoostOnHold(-1, timelineFocused = false, enabled = true))
        assertEquals(false, shouldBoostOnHold(1, timelineFocused = true, enabled = true))
        assertEquals(false, shouldBoostOnHold(1, timelineFocused = false, enabled = false))
    }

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
