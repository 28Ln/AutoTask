/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import top.xjunz.tasker.R
import top.xjunz.tasker.task.risk.SignalHub as RiskSignalHub
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.data.InboxItem
import top.xjunz.tasker.ui.platform.inbox.InboxConfirmController

/**
 * AT-UI-010 收件箱：HIGH RISK / SENSITIVE 分组，逐条勾选（无全选），
 * 确认后 5 秒撤销窗口，未选项保留并显示 TTL，金额标注「不是模拟金额」。
 *
 * 使用 [InboxConfirmController] 的延迟提交：撤销窗口结束前不执行任何动作，
 * 只把「已选且未过期」的条目交给 executor，避免整组放行。
 */
class InboxPage(
    private val host: PlatformPageHost,
    private val kit: PlatformPageKit = PlatformPageKit(host.hostContext()),
    private val controller: InboxConfirmController = InboxConfirmController()
) : LinearLayout(host.hostContext()), PageBound {

    private var items: List<InboxItem> = emptyList()
    private var filter = "all"
    private var filterRow: PlatformFilterRow? = null
    private val handler = Handler(Looper.getMainLooper())
    private var undoRunnable: Runnable? = null
    private var countdownRunnable: Runnable? = null
    private lateinit var listContainer: LinearLayout
    private lateinit var impactContainer: LinearLayout
    private lateinit var confirmButton: MaterialButton
    private lateinit var selectedLabel: TextView
    private var busy = false

    init {
        orientation = VERTICAL
    }

    override fun bind(state: PlatformUiState?) {
        if (state == null) renderError { host.reload() } else render(state)
    }

    fun renderError(retry: () -> Unit) {
        removeAllViews()
        cancelUndo()
        controller.reset()
        addView(kit.header(R.string.autotask_route_inbox, R.string.autotask_inbox_intro2))
        addView(kit.errorState(
            host.hostContext().getString(R.string.autotask_logs_error_title),
            host.hostContext().getString(R.string.autotask_logs_error_body),
            retry
        ))
    }

    fun render(state: PlatformUiState) {
        removeAllViews()
        items = state.inbox.sortedBy { it.queuedAt }
        val ctx = host.hostContext()
        addView(kit.header(R.string.autotask_route_inbox, R.string.autotask_inbox_intro2))

        if (items.isEmpty()) {
            addView(kit.emptyState(
                ctx.getString(R.string.autotask_inbox_empty_title),
                ctx.getString(R.string.autotask_inbox_empty_body)
            ), kit.cardParams(10))
            addRecent()
            return
        }

        // 规则横幅。
        addView(kit.card(
            ctx.getString(R.string.autotask_inbox_rule_title),
            null,
            stroke = R.color.autotask_red_line,
            fill = R.color.autotask_red_soft
        ) {
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_inbox_rule_body)
                setTextColor(kit.color(R.color.autotask_red))
            })
        }, kit.cardParams(10))

        listContainer = LinearLayout(ctx).apply { orientation = VERTICAL }
        filterRow = PlatformFilterRow(ctx) { key ->
            filter = key
            filterRow?.render(inboxFilters(), filter)
            rebuildTickets()
        }.apply {
            render(inboxFilters(), filter)
        }
        addView(filterRow, kit.cardParams(10))
        addView(listContainer, kit.cardParams(0))
        rebuildTickets()

        impactContainer = LinearLayout(ctx).apply { orientation = VERTICAL }
        addView(impactContainer, kit.cardParams(10))
        rebuildImpact()

        addRecent()
    }

    private fun rebuildTickets() {
        if (!::listContainer.isInitialized) return
        val ctx = host.hostContext()
        listContainer.removeAllViews()
        val high = items.filter { isHigh(it) }
        val sensitive = items.filterNot { isHigh(it) }
        val visibleHigh = if (filter == "sensitive") emptyList() else high
        val visibleSensitive = if (filter == "high") emptyList() else sensitive
        if (visibleHigh.isNotEmpty()) {
            listContainer.addView(groupHeader(
                ctx.getString(R.string.autotask_inbox_group_high, visibleHigh.size),
                ttlLabel(visibleHigh.minOf { it.expiresAt })
            ))
            visibleHigh.forEach { listContainer.addView(ticket(it)) }
        }
        if (visibleSensitive.isNotEmpty()) {
            listContainer.addView(groupHeader(
                ctx.getString(R.string.autotask_inbox_group_sensitive, visibleSensitive.size),
                ctx.getString(R.string.autotask_inbox_undo_group)
            ))
            visibleSensitive.forEach { listContainer.addView(ticket(it)) }
        }
    }

    private fun isHigh(item: InboxItem): Boolean =
        item.group.contains("合约") || item.group.contains("事件") || item.amount != null

    private fun inboxFilters(): List<PlatformFilterRow.Option> {
        val ctx = host.hostContext()
        val high = items.count { isHigh(it) }
        return listOf(
            PlatformFilterRow.Option("all", ctx.getString(R.string.autotask_inbox_filter_all), items.size),
            PlatformFilterRow.Option("high", ctx.getString(R.string.autotask_inbox_filter_high), high),
            PlatformFilterRow.Option(
                "sensitive",
                ctx.getString(R.string.autotask_inbox_filter_sensitive),
                items.size - high
            )
        )
    }

    private fun groupHeader(title: String, right: String): LinearLayout =
        LinearLayout(host.hostContext()).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(kit.dp(10), kit.dp(14), kit.dp(10), kit.dp(4))
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = title
                setTextColor(kit.color(R.color.autotask_red))
                layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = right
                setTextColor(kit.color(R.color.autotask_text_3))
            })
        }

    private fun ticket(item: InboxItem): LinearLayout {
        val ctx = host.hostContext()
        val expired = item.isExpired()
        val checked = controller.isSelected(item.id)
        val highRisk = isHigh(item)
        return LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = kit.dp(64)
            setPadding(kit.dp(10), kit.dp(10), kit.dp(10), kit.dp(10))
            background = androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.bg_autotask_task_row)
            isEnabled = !expired
            alpha = if (expired) 0.5f else 1f
            contentDescription = item.taskTitle + " " + item.signal
            addView(CheckBox(ctx).apply {
                isChecked = checked
                isClickable = false
                isFocusable = false
                buttonTintList = ColorStateList.valueOf(kit.color(R.color.autotask_accent))
                layoutParams = LayoutParams(kit.dp(36), kit.dp(48))
            })
            addView(LinearLayout(ctx).apply {
                orientation = VERTICAL
                layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_H3)
                    text = item.taskTitle + " · " + item.signal
                    maxLines = 1
                })
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_BodySmall)
                    text = if (highRisk && item.amount != null) {
                        ctx.getString(R.string.autotask_inbox_amount_real, item.amount)
                    } else {
                        item.group + " · " + ctx.getString(R.string.autotask_inbox_amount_real, item.amount ?: "—")
                    }
                    setTextColor(if (highRisk) kit.color(R.color.autotask_red) else kit.color(R.color.autotask_text_2))
                })
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = ttlLabel(item.expiresAt)
                setTextColor(kit.color(if (expired) R.color.autotask_text_3 else R.color.autotask_amber))
                setPadding(kit.dp(8), 0, 0, 0)
            })
            setOnClickListener {
                if (expired) return@setOnClickListener
                if (controller.toggle(item)) {
                    rebuildTickets(); rebuildImpact()
                }
            }
        }
    }

    private fun ttlLabel(expiresAt: Long): String {
        val remaining = (expiresAt - System.currentTimeMillis()).coerceAtLeast(0)
        if (remaining <= 0) return ""
        val minutes = remaining / 60_000
        val seconds = (remaining % 60_000) / 1_000
        return if (minutes < 1) {
            "$seconds 秒后失效"
        } else {
            "%d:%02d 失效".format(minutes, seconds)
        }
    }

    private fun rebuildImpact() {
        if (!::impactContainer.isInitialized) return
        val ctx = host.hostContext()
        impactContainer.removeAllViews()
        val selected = items.filter { controller.isSelected(it.id) }
        impactContainer.addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_BodySmall)
            text = ctx.getString(R.string.autotask_inbox_impact_execute, selected.size)
        })
        val earliest = (selected.ifEmpty { items }).minOfOrNull { it.expiresAt } ?: 0L
        impactContainer.addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            text = ctx.getString(R.string.autotask_inbox_impact_ttl, kit.formatTime(earliest, "HH:mm"))
            setTextColor(kit.color(R.color.autotask_text_3))
            setPadding(0, kit.dp(4), 0, 0)
        })
        impactContainer.addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            text = ctx.getString(R.string.autotask_inbox_impact_undo)
            setTextColor(kit.color(R.color.autotask_text_3))
        })

        val actionRow = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, kit.dp(8), 0, 0)
        }
        selectedLabel = TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            text = ctx.getString(R.string.autotask_inbox_selected, selected.size, items.size)
            layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        actionRow.addView(selectedLabel)
        confirmButton = MaterialButton(ctx).apply {
            isAllCaps = false
            minWidth = 0
            minHeight = 0
            insetTop = 0
            insetBottom = 0
            cornerRadius = kit.dp(12)
            setPadding(kit.dp(16), 0, kit.dp(16), 0)
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, kit.dp(44))
            if (selected.isEmpty()) {
                text = ctx.getString(R.string.autotask_inbox_confirm_disabled)
                isEnabled = false
                setTextColor(kit.color(R.color.autotask_text_3))
                backgroundTintList = ColorStateList.valueOf(kit.color(R.color.autotask_surface_2))
            } else {
                text = ctx.getString(R.string.autotask_inbox_confirm_n, selected.size)
                setTextColor(kit.color(R.color.autotask_accent_on))
                backgroundTintList = ColorStateList.valueOf(kit.color(R.color.autotask_red))
                setOnClickListener { beginConfirm() }
            }
        }
        actionRow.addView(confirmButton)
        impactContainer.addView(actionRow)
        if (selected.isNotEmpty()) {
            impactContainer.addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = ctx.getString(R.string.autotask_inbox_confirm_note, kit.formatTime(earliest, "HH:mm"))
                setTextColor(kit.color(R.color.autotask_text_3))
                setPadding(0, kit.dp(6), 0, 0)
            })
        }
    }

    private fun beginConfirm() {
        if (busy) return
        val ctx = host.hostContext()
        val pending = controller.beginConfirm(items)
        if (pending.isEmpty()) {
            host.toast(ctx.getString(R.string.autotask_inbox_select_one))
            return
        }
        busy = true
        rebuildConfirmOverlay(pending.size)
        // 5 秒撤销窗口：结束才真正提交。
        undoRunnable = Runnable {
            busy = false
            commitNow()
        }.also { handler.postDelayed(it, InboxConfirmController.UNDO_WINDOW_MS) }
        countdownRunnable = object : Runnable {
            var remaining = 5
            override fun run() {
                if (remaining <= 0) return
                updateCountdown(remaining)
                remaining--
                handler.postDelayed(this, 1_000)
            }
        }.also { it.run() }
    }

    private lateinit var overlay: LinearLayout

    private fun rebuildConfirmOverlay(n: Int) {
        if (::overlay.isInitialized) removeView(overlay)
        val ctx = host.hostContext()
        overlay = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(kit.dp(12), kit.dp(10), kit.dp(6), kit.dp(10))
            background = androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.bg_autotask_task_row)
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_inbox_confirmed_toast, n)
                layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(kit.button(R.string.autotask_inbox_undo, primary = false) {
                if (controller.undo()) {
                    cancelUndo()
                    busy = false
                    host.toast(ctx.getString(R.string.autotask_inbox_undone_toast, n))
                    renderReload()
                }
            })
        }
        addView(overlay, kit.cardParams(10))
    }

    private fun updateCountdown(remaining: Int) {
        if (!::overlay.isInitialized) return
        val label = overlay.getChildAt(0) as? TextView ?: return
        val n = controller.selectedCount()
        label.text = host.hostContext().getString(R.string.autotask_inbox_confirmed_toast, n) +
            " · " + remaining + "s"
    }

    private fun commitNow() {
        cancelUndo()
        val toCommit = controller.commit(items)
        if (toCommit.isEmpty()) {
            if (::overlay.isInitialized) removeView(overlay)
            renderReload()
            return
        }
        // D04：逐条调用真实风控确认；只放行被勾选的 pendingId，
        // 不再出现“页面显示确认 N 条、后台整组放行”的分裂语义。
        val confirmed = toCommit.filter { item ->
            item.pendingId > 0L && RiskSignalHub.onUserConfirmed(item.pendingId)
        }
        controller.markSettled(toCommit)
        if (::overlay.isInitialized) removeView(overlay)
        val msg = if (confirmed.size == toCommit.size) {
            host.hostContext().getString(R.string.autotask_inbox_confirmed_toast, confirmed.size)
        } else {
            "已执行 ${confirmed.size} 条，${toCommit.size - confirmed.size} 条已过期或服务未运行"
        }
        host.toast(msg)
        host.reload()
    }

    private fun cancelUndo() {
        undoRunnable?.let(handler::removeCallbacks)
        countdownRunnable?.let(handler::removeCallbacks)
        undoRunnable = null
        countdownRunnable = null
    }

    private fun renderReload() {
        host.pageScope().launch {
            val state = host.loadState() ?: return@launch
            render(state)
        }
    }

    private fun addRecent() {
        val ctx = host.hostContext()
        addView(kit.sectionTitle(R.string.autotask_inbox_recent_title, "CLOSED"), kit.cardParams(6))
        val settled = controller.settledRecords
        if (settled.isEmpty()) {
            addView(kit.body(ctx.getString(R.string.autotask_inbox_recent_none)), kit.cardParams(2))
            return
        }
        settled.take(5).forEach { rec ->
            addView(kit.card(rec.title, rec.detail) {
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = kit.formatTime(rec.at, "HH:mm") + " · " +
                        ctx.getString(if (rec.undone) R.string.autotask_inbox_state_undo else R.string.autotask_inbox_state_confirmed)
                    setTextColor(kit.color(R.color.autotask_green))
                })
            }, kit.cardParams(6))
        }
    }

    override fun onDetachedFromWindow() {
        cancelUndo()
        super.onDetachedFromWindow()
    }
}
