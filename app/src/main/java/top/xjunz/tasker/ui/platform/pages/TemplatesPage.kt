/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.task.import.ImportConflict
import top.xjunz.tasker.task.import.TaskImporter
import top.xjunz.tasker.ui.platform.data.TemplatePackageItem
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute
import top.xjunz.tasker.ui.platform.sheet.PlatformSheet
import top.xjunz.tasker.ui.platform.data.TemplateRisk

/**
 * AT-UI-008 模板包：PK-01/02/03、事件合约高风险第 3 包、冲突默认保留两者、
 * 内置 `.xtsks` 安装与「从文件导入」入口。
 *
 * 只读 `PlatformUiState.templates`；安装交给 [TaskImporter]，不改存储格式。
 */
class TemplatesPage(
    private val host: PlatformPageHost,
    private val kit: PlatformPageKit = PlatformPageKit(host.hostContext())
) : LinearLayout(host.hostContext()) {

    private enum class Filter(@StringRes val label: Int, val match: (TemplatePackageItem) -> Boolean) {
        ALL(R.string.autotask_tpl_filter_all, { true }),
        EFFICIENCY(R.string.autotask_tpl_filter_efficiency, { it.id == "efficiency" }),
        WECHAT(R.string.autotask_tpl_filter_wechat, { it.id == "wechat" }),
        SCENARIO(R.string.autotask_tpl_filter_scenario, { it.id == "event_contract" })
    }

    private var all: List<TemplatePackageItem> = emptyList()
    private var filter = Filter.ALL
    private var conflict = ImportConflict.KEEP_BOTH
    private lateinit var head: android.widget.TextView

    init {
        orientation = VERTICAL
    }

    fun render(views: List<TemplatePackageItem>) {
        all = views
        rebuild()
    }

    fun renderError(retry: () -> Unit) {
        removeAllViews()
        addView(kit.header(R.string.autotask_tpl_title, R.string.autotask_shell_templates_desc))
        addView(kit.errorState(
            host.hostContext().getString(R.string.autotask_workbench_error_title),
            host.hostContext().getString(R.string.autotask_workbench_error_body),
            retry
        ))
    }

    private fun rebuild() {
        removeAllViews()
        val ctx = host.hostContext()
        if (all.isEmpty()) {
            addView(kit.header(R.string.autotask_tpl_title, R.string.autotask_tpl_banner_body))
            addView(kit.emptyState(
                host.hostContext().getString(R.string.autotask_tpl_title),
                host.hostContext().getString(R.string.autotask_tpl_empty),
                R.string.autotask_tpl_import_file
            ) { host.importFromFile() })
            return
        }
        val visible = all.filter(filter.match)

        // 页头：标题 + 计数；右侧导入图标。
        val headerRow = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        val titleBlock = LinearLayout(ctx).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleBlock.addView(android.widget.TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_H1)
            text = ctx.getString(R.string.autotask_tpl_title)
        })
        head = android.widget.TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            setPadding(0, kit.dp(4), 0, 0)
        }
        titleBlock.addView(head)
        headerRow.addView(titleBlock)
        headerRow.addView(importIconButton())
        addView(headerRow)
        head.text = ctx.getString(R.string.autotask_tpl_count, all.size, all.sumOf { it.taskCount })

        // 说明横幅（不可关闭）。
        addView(banner(
            R.string.autotask_tpl_banner_title,
            R.string.autotask_tpl_banner_body,
            R.color.autotask_accent_soft,
            R.color.autotask_accent_line,
            R.color.autotask_accent
        ), kit.cardParams(10))

        // 筛选：AT-1TO1-005 与任务/日志共用同一套 chips。
        val filterRow = PlatformFilterRow(ctx) { key ->
            filter = runCatching { Filter.valueOf(key) }.getOrDefault(Filter.ALL)
            rebuild()
        }
        filterRow.render(
            Filter.values().map { item ->
                val count = all.count(item.match)
                PlatformFilterRow.Option(
                    item.name,
                    ctx.getString(item.label, count).substringBefore(' '),
                    count
                )
            },
            filter.name
        )
        addView(filterRow, kit.cardParams(10))

        visible.forEach { addView(packCard(it), kit.cardParams(10)) }

        // 导入区 + 冲突策略。
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_tpl_import_file),
            ctx.getString(R.string.autotask_tpl_import_file_desc)
        ) { host.importFromFile() }, kit.cardParams(12))
        addView(conflictCard(), kit.cardParams(10))

        addView(kit.note(ctx.getString(R.string.autotask_tpl_note)), kit.cardParams(8))
        addRecent()
    }

    private fun importIconButton(): View {
        val ctx = host.hostContext()
        val btn = MaterialButton(ctx).apply {
            text = "＋"
            isAllCaps = false
            textSize = 18f
            minWidth = 0
            minHeight = 0
            insetTop = 0
            insetBottom = 0
            setPadding(kit.dp(10), 0, kit.dp(10), 0)
            layoutParams = LayoutParams(kit.dp(48), kit.dp(48))
            contentDescription = ctx.getString(R.string.autotask_action_import)
            setTextColor(kit.color(R.color.autotask_accent))
            backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            setOnClickListener { host.importFromFile() }
        }
        return btn
    }

    private fun banner(
        @StringRes title: Int,
        @StringRes body: Int,
        @androidx.annotation.ColorRes fill: Int,
        @androidx.annotation.ColorRes stroke: Int,
        @androidx.annotation.ColorRes textColor: Int
    ): MaterialCardView {
        val ctx = host.hostContext()
        return kit.card(ctx.getString(title), null, stroke, fill) {
            addView(android.widget.TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(body)
                setTextColor(kit.color(textColor))
            })
        }
    }

    private fun packCard(item: TemplatePackageItem): MaterialCardView {
        val ctx = host.hostContext()
        val high = item.risk == TemplateRisk.HIGH
        val card = kit.card(
            item.title,
            item.summary,
            stroke = if (high) R.color.autotask_red_line else R.color.autotask_line,
            fill = if (high) R.color.autotask_red_soft else R.color.autotask_surface
        ) {
            // code + task count chip row.
            addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, kit.dp(8), 0, 0)
                addView(kit.chip(
                    item.code,
                    R.color.autotask_surface_2,
                    kit.color(R.color.autotask_text_2)
                ))
                addView(kit.chip(
                    ctx.getString(R.string.autotask_tpl_tasks, item.taskCount),
                    if (high) R.color.autotask_red_soft else R.color.autotask_surface_2,
                    if (high) kit.color(R.color.autotask_red) else kit.color(R.color.autotask_text_2)
                ))
            })
            // Tag pills.
            addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                setPadding(0, kit.dp(6), 0, 0)
                item.tags.take(4).forEach { tag ->
                    addView(kit.chip(
                        tag,
                        if (high) R.color.autotask_red_soft else R.color.autotask_surface_2,
                        if (high) kit.color(R.color.autotask_red) else kit.color(R.color.autotask_text_2)
                    ))
                }
            })
            // Footnote.
            if (item.footnote.isNotBlank()) {
                addView(android.widget.TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = item.footnote
                    setTextColor(
                        if (high) kit.color(R.color.autotask_red) else kit.color(R.color.autotask_text_3)
                    )
                    setPadding(0, kit.dp(8), 0, 0)
                })
            }
            // Actions.
            addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = android.view.Gravity.END
                setPadding(0, kit.dp(10), 0, 0)
                if (item.installable) {
                    addView(MaterialButton(ctx).apply {
                        text = ctx.getString(R.string.autotask_tpl_import_short)
                        isAllCaps = false
                        minWidth = 0
                        minHeight = 0
                        insetTop = 0
                        insetBottom = 0
                        cornerRadius = kit.dp(12)
                        setPadding(kit.dp(16), 0, kit.dp(16), 0)
                        layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, kit.dp(40))
                        setTextColor(kit.color(R.color.autotask_accent_on))
                        backgroundTintList = ColorStateList.valueOf(
                            if (high) kit.color(R.color.autotask_red) else kit.color(R.color.autotask_accent)
                        )
                        setOnClickListener { openSheet(item) }
                    })
                } else if (high) {
                    addView(kit.button(R.string.autotask_tpl_inbox_action, primary = true) {
                        host.openSubpage(PlatformRoute.INBOX)
                    })
                }
            })
        }
        card.isClickable = true
        card.contentDescription = "${item.title} ${item.summary}"
        card.setOnClickListener { openSheet(item) }
        return card
    }

    private fun openSheet(item: TemplatePackageItem) {
        val ctx = host.hostContext()
        val message = buildString {
            append(item.summary)
            append("\n\n")
            append(ctx.getString(R.string.autotask_tpl_sheet_tasks))
            append("\n")
            if (item.taskTitles.isEmpty()) append("—") else append(item.taskTitles.joinToString("\n") { "· $it" })
            append("\n\n")
            append(ctx.getString(R.string.autotask_tpl_install_note))
        }
        PlatformSheet.show(
            context = ctx,
            title = "${item.code} · ${item.title}",
            body = message,
            secondaryLabel = ctx.getString(R.string.autotask_action_cancel),
            primaryLabel = if (item.installable) {
                ctx.getString(R.string.autotask_tpl_import_action, item.taskCount)
            } else {
                null
            },
            onPrimary = if (item.installable) {
                { install(item) }
            } else {
                null
            },
            risk = item.risk == TemplateRisk.HIGH
        )
    }

    private fun install(item: TemplatePackageItem) {
        val ctx = host.hostContext()
        host.pageScope().launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = app.assets.open(item.assetFile!!).use { it.readBytes() }
                    val (tasks, rejected) = TaskImporter.parseStream(bytes.inputStream())
                    val outcome = TaskImporter.apply(tasks, conflict)
                    outcome.copy(rejected = rejected)
                }
            }
            result.onFailure {
                host.toast(ctx.getString(R.string.autotask_tpl_install_failed, it.localizedMessage ?: "?"))
            }
            result.onSuccess { outcome ->
                if (outcome.empty) {
                    host.toast(ctx.getString(R.string.autotask_tpl_install_empty))
                } else {
                    host.toast(
                        ctx.getString(
                            R.string.autotask_tpl_install_result,
                            outcome.added.size,
                            outcome.overwritten.size,
                            outcome.skipped.size,
                            outcome.rejected
                        )
                    )
                }
                host.reload()
            }
        }
    }

    private fun conflictCard(): MaterialCardView {
        val ctx = host.hostContext()
        return kit.card(ctx.getString(R.string.autotask_tpl_conflict_title)) {
            val options = listOf(
                ImportConflict.KEEP_BOTH to R.string.autotask_tpl_conflict_keep,
                ImportConflict.OVERWRITE to R.string.autotask_tpl_conflict_overwrite,
                ImportConflict.SKIP to R.string.autotask_tpl_conflict_skip
            )
            addView(kit.segmented(
                options.map { ctx.getString(it.second) },
                ctx.getString(options.first { it.first == conflict }.second)
            ) { label ->
                conflict = options.first { ctx.getString(it.second) == label }.first
                rebuild()
            })
            addView(kit.note(ctx.getString(R.string.autotask_tpl_conflict_note)))
        }
    }

    private fun addRecent() {
        val ctx = host.hostContext()
        addView(kit.sectionTitle(R.string.autotask_tpl_recent_title, "RECENT"), kit.cardParams(6))
        val last = TaskImporter.lastImport
        if (last == null) {
            addView(kit.body(ctx.getString(R.string.autotask_tpl_recent_empty)), kit.cardParams(2))
            return
        }
        addView(kit.card("${last.importedCount} 个任务", null) {
            addView(kit.body(
                ctx.getString(
                    R.string.autotask_tpl_recent_item,
                    last.importedCount,
                    ctx.getString(R.string.autotask_tpl_conflict_keep)
                )
            ))
        }, kit.cardParams(6))
    }
}