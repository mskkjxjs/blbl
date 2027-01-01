package blbl.cat3399.feature.video.comment

import android.view.KeyEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommentReplyShortcutTest {
    private val actions = mutableListOf<String>()
    private val ok = KeyEvent.KEYCODE_DPAD_CENTER

    private fun TestScope.shortcut() =
        CommentReplyShortcut(
            scope = this,
            doubleTapTimeoutMs = 300L,
            longPressTimeoutMs = 500L,
            onClick = { actions.add("click") },
            onLongClick = { actions.add("long") },
            onReply = { actions.add("reply") },
        )

    private fun CommentReplyShortcut.tap(key: Int = ok) {
        assertTrue(onKeyDown(key, repeatCount = 0))
        assertTrue(onKeyUp(key, canceled = false))
    }

    @Test
    fun singleAndSlowTapsKeepTheirNormalAction() = runTest {
        val shortcut = shortcut()
        shortcut.tap()
        advanceTimeBy(299)
        assertTrue(actions.isEmpty())
        advanceTimeBy(2)
        assertEquals(listOf("click"), actions)
        shortcut.tap()
        advanceUntilIdle()
        assertEquals(listOf("click", "click"), actions)
    }

    @Test
    fun secondPressDefersClickUntilReleaseAndOnlyRepliesOnce() = runTest {
        val shortcut = shortcut()
        shortcut.tap()
        advanceTimeBy(250)
        shortcut.onKeyDown(ok, repeatCount = 0)
        advanceTimeBy(100)
        assertTrue(actions.isEmpty())
        shortcut.onKeyUp(ok, canceled = false)
        shortcut.onKeyUp(ok, canceled = false)
        advanceUntilIdle()
        assertEquals(listOf("reply"), actions)
    }

    @Test
    fun heldKeyWithOrWithoutRepeatsOnlyLongClicks() = runTest {
        val shortcut = shortcut()
        shortcut.onKeyDown(ok, repeatCount = 0)
        advanceTimeBy(501)
        shortcut.onKeyDown(ok, repeatCount = 1)
        shortcut.onKeyUp(ok, canceled = false)
        shortcut.tap()
        shortcut.onKeyDown(ok, repeatCount = 0)
        shortcut.onKeyDown(ok, repeatCount = 1)
        shortcut.onKeyDown(ok, repeatCount = 2)
        shortcut.onKeyUp(ok, canceled = false)
        advanceUntilIdle()
        assertEquals(listOf("long", "long"), actions)
    }

    @Test
    fun interruptedGesturesCannotReplyOnAnotherCard() = runTest {
        val first = shortcut()
        val second = shortcut()
        first.tap()
        first.cancel()
        second.tap()
        second.onKeyDown(ok, repeatCount = 0)
        second.onKeyUp(ok, canceled = true)
        advanceUntilIdle()
        assertTrue(actions.isEmpty())
        first.tap()
        second.tap()
        advanceUntilIdle()
        assertEquals(listOf("click", "click"), actions)
    }

    @Test
    fun navigationCancelsThePendingClickAndReachesTheGrid() = runTest {
        val shortcut = shortcut()
        shortcut.tap()
        assertFalse(shortcut.onKeyDown(KeyEvent.KEYCODE_DPAD_DOWN, repeatCount = 0))
        assertFalse(shortcut.onKeyUp(KeyEvent.KEYCODE_DPAD_DOWN, canceled = false))
        shortcut.tap()
        advanceUntilIdle()
        assertEquals(listOf("click"), actions)
    }

    @Test
    fun differentConfirmKeysDoNotFormADoublePress() = runTest {
        val shortcut = shortcut()
        shortcut.tap()
        shortcut.tap(KeyEvent.KEYCODE_ENTER)
        advanceUntilIdle()
        assertEquals(listOf("click"), actions)
        shortcut.tap(KeyEvent.KEYCODE_NUMPAD_ENTER)
        shortcut.tap(KeyEvent.KEYCODE_NUMPAD_ENTER)
        advanceUntilIdle()
        assertEquals(listOf("click", "reply"), actions)
    }
}
