package blbl.cat3399.feature.settings

import android.annotation.SuppressLint
import android.content.Context
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import blbl.cat3399.R
import blbl.cat3399.core.net.BiliClient
import blbl.cat3399.core.prefs.AppPrefs
import blbl.cat3399.core.ui.popup.AppPopup
import blbl.cat3399.databinding.ItemSidebarSectionBinding
import blbl.cat3399.ui.MainRootNavRegistry
import blbl.cat3399.ui.SidebarNavAdapter

internal fun showSidebarSections(context: Context, onDismiss: () -> Unit) {
    lateinit var list: RecyclerView
    AppPopup.custom(
        context = context,
        title = "侧栏分区 · 拖动排序，点击切换显示",
        actions = emptyList(),
        preferredActionRole = null,
        autoFocus = false,
        onModalAttached = { AppPopup.applyManagedListLayout(it, list, list.adapter!!.itemCount) },
        onDismiss = onDismiss,
    ) { dialogContext ->
        list = LayoutInflater.from(dialogContext)
            .inflate(R.layout.view_popup_choice_list, null, false) as RecyclerView
        list.layoutManager = LinearLayoutManager(dialogContext)
        list.adapter = SidebarSectionAdapter()
        list
    }
}

private class SidebarSectionAdapter : RecyclerView.Adapter<SidebarSectionAdapter.Holder>() {
    class Holder(val row: ItemSidebarSectionBinding) : RecyclerView.ViewHolder(row.root)

    private val prefs = BiliClient.prefs
    private val sections = MainRootNavRegistry.orderedSpecs().toMutableList()
    private val hidden = prefs.hiddenSidebarKeys.toMutableSet()

    private val drag = ItemTouchHelper(
        object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(list: RecyclerView, source: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) =
                move(source.bindingAdapterPosition, target.bindingAdapterPosition)

            override fun onSwiped(holder: RecyclerView.ViewHolder, direction: Int) = Unit

            override fun onSelectedChanged(holder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(holder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) holder?.itemView?.isSelected = true
            }

            override fun clearView(list: RecyclerView, holder: RecyclerView.ViewHolder) {
                super.clearView(list, holder)
                holder.itemView.isSelected = false
            }
        },
    )

    init { setHasStableIds(true) }

    override fun getItemId(position: Int) = sections[position].navId.toLong()
    override fun getItemCount() = sections.size
    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) = drag.attachToRecyclerView(recyclerView)
    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) = drag.attachToRecyclerView(null)

    private fun move(from: Int, to: Int): Boolean {
        if (from !in sections.indices || to !in sections.indices || from == to) return false
        sections.add(to, sections.removeAt(from))
        notifyItemMoved(from, to)
        prefs.sidebarOrder = sections.map { it.key }
        return true
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val row = ItemSidebarSectionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        val holder = Holder(row)
        row.dragHandle.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) drag.startDrag(holder)
            true
        }
        row.root.setOnKeyListener { _, key, event ->
            val offset = when (key) {
                KeyEvent.KEYCODE_DPAD_LEFT -> -1
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                else -> return@setOnKeyListener false
            }
            val index = holder.bindingAdapterPosition
            if (event.action == KeyEvent.ACTION_DOWN) move(index, index + offset)
            true
        }
        return holder
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val section = sections[position]
        val home = section.navId == SidebarNavAdapter.ID_HOME
        val row = holder.row
        row.tvLabel.setText(section.titleRes)
        fun render() {
            row.tvCheck.text = when {
                home -> "常驻"
                section.key in hidden -> "隐藏"
                else -> "✓"
            }
            row.tvCheck.alpha = if (!home && section.key in hidden) 0.6f else 1f
        }
        render()
        row.root.setOnClickListener {
            if (home) return@setOnClickListener
            if (!hidden.add(section.key)) hidden.remove(section.key)
            prefs.hiddenSidebarKeys = hidden.toList()
            if (section.key in hidden && section.startupPageKey == prefs.startupPage) {
                prefs.startupPage = AppPrefs.STARTUP_PAGE_HOME
            }
            render()
        }
    }
}
