package blbl.cat3399.feature.video.comment

import android.view.KeyEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One focused comment card. Wait for the second key-up before opening the editor. */
internal class CommentReplyShortcut(
    private val scope: CoroutineScope,
    private val doubleTapTimeoutMs: Long,
    private val longPressTimeoutMs: Long,
    private val onClick: () -> Unit,
    private val onLongClick: () -> Unit,
    private val onReply: () -> Unit,
) {
    private var pressedKey: Int? = null
    private var firstTapKey: Int? = null
    private var timeout: Job? = null

    fun onKeyDown(keyCode: Int, repeatCount: Int): Boolean {
        if (!isConfirmKey(keyCode)) {
            cancel()
            return false
        }
        if (repeatCount > 0) {
            if (pressedKey == keyCode) longPress()
            return true
        }

        // A second press can start inside the double-tap window and finish just outside it.
        timeout?.cancel()
        if (pressedKey != null || firstTapKey != keyCode) firstTapKey = null
        pressedKey = keyCode
        timeout = scope.launch {
            delay(longPressTimeoutMs)
            longPress()
        }
        return true
    }

    fun onKeyUp(keyCode: Int, canceled: Boolean): Boolean {
        if (pressedKey != keyCode) return isConfirmKey(keyCode)
        val reply = firstTapKey == keyCode
        cancel()
        if (canceled) return true
        if (reply) {
            onReply()
            return true
        }

        firstTapKey = keyCode
        timeout = scope.launch {
            delay(doubleTapTimeoutMs)
            firstTapKey = null
            onClick()
        }
        return true
    }

    private fun isConfirmKey(keyCode: Int): Boolean =
        keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER

    private fun longPress() {
        cancel()
        onLongClick()
    }

    fun cancel() {
        timeout?.cancel()
        timeout = null
        pressedKey = null
        firstTapKey = null
    }
}
