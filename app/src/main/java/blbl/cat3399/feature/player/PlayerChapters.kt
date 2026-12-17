package blbl.cat3399.feature.player

import android.app.Dialog
import android.graphics.Color
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.doOnNextLayout
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import blbl.cat3399.core.api.video.VideoChapter
import blbl.cat3399.core.image.ImageLoader
import blbl.cat3399.core.image.ImageUrl
import blbl.cat3399.databinding.DialogChaptersBinding
import blbl.cat3399.databinding.ItemPlayerChapterBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun chapterRange(item: VideoChapter, fallbackEndMs: Long?): String {
    val end = item.endMs ?: fallbackEndMs
    val start = formatHms(item.startMs)
    return if (end != null && end > item.startMs) "$start - ${formatHms(end)}" else start
}

internal fun PlayerActivity.showChapters(chapters: List<VideoChapter>) {
    val engine = player ?: return
    if (chapters.isEmpty() || chapterPopup?.isShowing == true) return
    val token = autoResumeToken
    val dialog = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen)
    val panel = DialogChaptersBinding.inflate(layoutInflater)
    val current = chapterIndexAt(chapters, engine.currentPosition)
    val duration = engine.duration.takeIf { it > 0 } ?: currentViewDurationMs
    val adapter = ChapterAdapter(chapters, current, duration) { item ->
        if (token != autoResumeToken || player !== engine) return@ChapterAdapter
        cancelPendingAutoResume(reason = "user_seek")
        cancelPendingAutoSkip(reason = "user_seek", markIgnored = true)
        cancelPendingAutoNext(reason = "user_seek", markCancelledByUser = false)
        cancelDeferredKeySeekPreview()
        engine.seekTo(item.startMs)
        requestDanmakuSegmentsForPosition(item.startMs, immediate = true)
        requestReportProgressOnce(reason = "user_seek_end")
        dialog.dismiss()
    }
    val layout = LinearLayoutManager(this)
    panel.chapters.layoutManager = layout
    panel.chapters.adapter = adapter
    panel.close.setOnClickListener { dialog.cancel() }
    dialog.setContentView(panel.root)
    dialog.setCanceledOnTouchOutside(true)
    dialog.setOnKeyListener { _, key, event ->
        if (key != KeyEvent.KEYCODE_DPAD_LEFT) false else {
            if (event.action == KeyEvent.ACTION_UP) dialog.cancel()
            true
        }
    }
    chapterPopup = dialog
    setControlsVisible(false)
    val width = binding.root.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
    val minWidth = (320 * resources.displayMetrics.density).toInt()
    dialog.window?.apply {
        setGravity(Gravity.RIGHT)
        setLayout((width * 0.42f).toInt().coerceIn(minWidth.coerceAtMost(width), width), ViewGroup.LayoutParams.MATCH_PARENT)
    }
    val observer = lifecycleScope.launch {
        while (token == autoResumeToken && player === engine) {
            delay(500)
            adapter.markCurrent(chapterIndexAt(chapters, engine.currentPosition))
        }
    }
    dialog.setOnCancelListener {
        if (token == autoResumeToken && !isFinishing && !isDestroyed) {
            setControlsVisible(true)
            if (!binding.root.isInTouchMode) binding.btnChapters.requestFocus()
        }
    }
    dialog.setOnDismissListener {
        observer.cancel()
        if (chapterPopup === dialog) chapterPopup = null
    }
    val first = current.coerceAtLeast(0)
    layout.scrollToPositionWithOffset(first, 0)
    panel.chapters.doOnNextLayout {
        if (!it.isInTouchMode) layout.findViewByPosition(first)?.requestFocus()
    }
    dialog.show()
}

private class ChapterAdapter(
    private val items: List<VideoChapter>,
    private var current: Int,
    private val durationMs: Long?,
    private val select: (VideoChapter) -> Unit,
) : RecyclerView.Adapter<ChapterAdapter.Row>() {
    class Row(val views: ItemPlayerChapterBinding) : RecyclerView.ViewHolder(views.root)

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Row(ItemPlayerChapterBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Row, position: Int) {
        val item = items[position]
        with(holder.views) {
            title.text = if (position == current) "▸  ${item.title}" else item.title
            title.setTextColor(if (position == current) 0xFFFF679A.toInt() else Color.WHITE)
            time.text = chapterRange(item, items.getOrNull(position + 1)?.startMs ?: durationMs)
            ImageLoader.loadInto(thumb, ImageUrl.cover(item.imageUrl))
            root.setOnClickListener { select(item) }
        }
    }

    fun markCurrent(index: Int) {
        if (index == current) return
        val old = current
        current = index
        if (old >= 0) notifyItemChanged(old)
        if (index >= 0) notifyItemChanged(index)
    }
}
