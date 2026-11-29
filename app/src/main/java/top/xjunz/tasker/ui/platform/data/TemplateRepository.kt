/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import top.xjunz.tasker.task.applet.option.AppletOptionFactory
import top.xjunz.tasker.task.storage.TaskStorage

enum class TemplateRisk {
    LOW,
    MEDIUM,
    HIGH
}

/**
 * 模板包。`code` 是设计稿里的 PK-0x 编号；`assetFile` 为内置可安装来源（assets 下的
 * .xtsks），null 表示该包当前没有可安装文件（例如未内置微信自动化）。
 */
data class TemplatePackageItem(
    val id: String,
    val code: String,
    val title: String,
    val summary: String,
    val risk: TemplateRisk,
    val tags: List<String>,
    val taskTitles: List<String>,
    val source: String,
    val assetFile: String? = null,
    val footnote: String = ""
) {
    val taskCount: Int get() = taskTitles.size
    val available: Boolean get() = taskTitles.isNotEmpty()
    val installable: Boolean get() = assetFile != null && available
}

class TemplateRepository {

    suspend fun load(): List<TemplatePackageItem> {
        if (!TaskStorage.exampleTaskLoaded) {
            runCatching { TaskStorage.loadExampleTasks(AppletOptionFactory) }
        }
        if (!TaskStorage.presetTaskLoaded) {
            runCatching { TaskStorage.loadPresetTasks(AppletOptionFactory) }
        }
        val examples = TaskStorage.getExampleTasks().map { it.title }
        val presets = TaskStorage.getPresetTasks().map { it.title }
        return listOf(
            TemplatePackageItem(
                id = "efficiency",
                code = "PK-01",
                title = "日常效率",
                summary = "签到 · 通知转发 · 剪贴板收藏 · 夜间静音",
                risk = TemplateRisk.LOW,
                tags = listOf("STARTER", "TIME", "NOTIFY", "NO-SHIZUKU"),
                // 平台自带示例任务作为「日常效率」的可安装内容；微信包单独展示。
                taskTitles = examples,
                source = "examples.xtsks",
                assetFile = if (examples.isEmpty()) null else "examples.xtsks",
                footnote = "推荐 · 安装后不自动启用"
            ),
            TemplatePackageItem(
                id = "wechat",
                code = "PK-02",
                title = "微信自动化",
                summary = "朋友圈 · 拦截微信 · 进出提示 · 自定义手势",
                risk = TemplateRisk.MEDIUM,
                tags = listOf("EXAMPLE", "UI EVENTS", "A11Y"),
                taskTitles = emptyList(),
                source = "未内置",
                assetFile = null,
                footnote = "未内置示例包；可从 .xtsks 导入"
            ),
            TemplatePackageItem(
                id = "event_contract",
                code = "PK-03",
                title = "事件合约",
                summary = "导航 · 页面临测 · 控件树 · UP / DOWN 下单",
                risk = TemplateRisk.HIGH,
                tags = listOf("SCENARIO", "HIGH RISK", "A11Y", "CONFIRM"),
                taskTitles = presets,
                source = "presets.xtsks",
                assetFile = if (presets.isEmpty()) null else "presets.xtsks",
                footnote = "P0 未过不接真实资金 · 安装后不自动运行"
            )
        )
    }
}