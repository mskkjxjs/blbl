package blbl.cat3399.feature.player

import android.view.View
import android.view.ViewConfiguration
import androidx.lifecycle.lifecycleScope
import blbl.cat3399.core.net.BiliClient
import blbl.cat3399.core.prefs.AppPrefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal fun directSeekEnabled() =
    BiliClient.prefs.playerHoldSeekMode == AppPrefs.PLAYER_HOLD_SEEK_MODE_DIRECT

internal fun directSeekTarget(position: Long, stepMs: Long, direction: Int, duration: Long): Long =
    (position + stepMs * direction).coerceIn(0L, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)

internal fun PlayerActivity.showDirectSeekBar(position: Long, duration: Long) {
    val bar = binding.directSeekBar
    if (bar.visibility != View.VISIBLE) {
        setControlsVisible(false)
        seekHintJob?.cancel()
        binding.tvSeekHint.visibility = View.GONE
        bar.pivotX = 0f
        bar.visibility = View.VISIBLE
        updatePersistentBottomProgressBarVisibility()
    }
    bar.scaleX = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
}

internal fun PlayerActivity.directSeekStep(direction: Int, previous: Long? = null): Long? {
    val engine = player ?: return null
    val duration = engine.duration.takeIf { it > 0 } ?: currentViewDurationMs ?: 0L
    val target = directSeekTarget(previous ?: engine.currentPosition, smartSeekStepMs(), direction, duration)
    cancelPendingAutoResume(reason = "user_seek")
    cancelPendingAutoSkip(reason = "user_seek", markIgnored = true)
    cancelPendingAutoNext(reason = "user_seek", markCancelledByUser = false)
    cancelDeferredKeySeekPreview()
    showDirectSeekBar(target, duration)
    engine.seekTo(target)
    requestDanmakuSegmentsForPosition(target, immediate = true)
    return target
}

internal fun PlayerActivity.beginDirectSeek(key: Int, direction: Int): Boolean {
    if (directSeekKey == key) return true
    directSeekJob?.cancel()
    clearKeySeekPending()
    directSeekKey = key
    var target = directSeekStep(direction) ?: return true
    directSeekJob = lifecycleScope.launch {
        delay(ViewConfiguration.getLongPressTimeout().toLong())
        while (isActive && directSeekKey == key) {
            val next = directSeekStep(direction, target) ?: break
            if (next == target) break
            target = next
            delay(300)
        }
    }
    return true
}

internal fun PlayerActivity.endDirectSeek(report: Boolean = true) {
    directSeekJob?.cancel()
    directSeekJob = null
    directSeekKey = 0
    if (binding.directSeekBar.visibility != View.VISIBLE) return
    binding.directSeekBar.visibility = View.GONE
    updatePersistentBottomProgressBarVisibility()
    if (report) requestReportProgressOnce(reason = "user_seek_end")
}
