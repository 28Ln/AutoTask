/*
 * Copyright (c) 2023 xjunz. All rights reserved.
 */

package top.xjunz.tasker.task.applet.option.registry

import androidx.core.text.buildSpannedString
import top.xjunz.tasker.R
import top.xjunz.tasker.bridge.ClipboardManagerBridge
import top.xjunz.tasker.engine.applet.action.createProcessor
import top.xjunz.tasker.engine.applet.action.optimisticVarRefAction
import top.xjunz.tasker.engine.applet.action.simpleSingleNonNullArgAction
import top.xjunz.tasker.ktx.firstGroupValue
import top.xjunz.tasker.ktx.foreColored
import top.xjunz.tasker.ktx.formatSpans
import top.xjunz.tasker.ktx.str
import top.xjunz.tasker.service.currentService
import top.xjunz.tasker.task.applet.action.DumpUiTree
import top.xjunz.tasker.task.applet.anno.AppletOrdinal
import top.xjunz.tasker.task.applet.value.VariantArgType

/**
 * @author xjunz 2023/01/06
 */
class TextActionRegistry(id: Int) : AppletOptionRegistry(id) {

    @AppletOrdinal(0x0000)
    val logcatText = appletOption(R.string.logcat_text) {
        optimisticVarRefAction<String> { value, refs, runtime ->
            runtime.snapshot?.logcat(value.format(*refs))
        }
    }.withValueArgument<String>(R.string.logcat_text, VariantArgType.TEXT_FORMAT)
        .withResult<String>(R.string.displayed_text)
        .withSingleValueAppletDescriber<String> { applet, t ->
            val bolds = applet.references.values.map {
                ("\${$it}").foreColored()
            }.toTypedArray()
            t?.formatSpans(*bolds)
        }.withTitleModifier(R.string.tip_logcat)

    @AppletOrdinal(0x0001)
    val extractText = appletOption(R.string.format_extract_text) {
        createProcessor { args, _ ->
            val src = args[0] as? String
            val regex = args[1] as? String
            if (regex == null) null else src?.firstGroupValue(regex)
        }
    }.withRefArgument<String>(R.string.text)
        .withValueArgument<String>(R.string.regex)
        .withResult<String>(R.string.extracted_text)
        .withHelperText(R.string.help_extract_text)
        .hasCompositeTitle()

    @AppletOrdinal(0x0002)
    val copyText = appletOption(R.string.format_copy_text) {
        simpleSingleNonNullArgAction<String> { text ->
            ClipboardManagerBridge.copyToClipboard(text)
            true
        }
    }.withUnaryArgument<String>(R.string.text)
        .hasCompositeTitle()

    @AppletOrdinal(0x0003)
    val makeToast = appletOption(R.string.make_toast) {
        optimisticVarRefAction<String> { value, refs, _ ->
            val text = value.format(*refs)
            currentService.overlayToastBridge.showOverlayToast(text)
        }
    }.withValueArgument<String>(R.string.msg_to_toast, VariantArgType.TEXT_FORMAT)
        .withResult<String>(R.string.displayed_text)
        .withSingleValueAppletDescriber<String> { applet, t ->
            val bolds = applet.references.values.map {
                ("\${$it}").foreColored()
            }.toTypedArray()
            t?.formatSpans(*bolds)
        }

    /*
     * fusion 新增：文本替换。对引用的文本值执行原文/替换文本的查找替换，
     * 替换结果经 withResult 暴露给下游规则引用。
     */
    @AppletOrdinal(0x0004)
    val replaceText = appletOption(R.string.format_replace_text) {
        createProcessor { args, _ ->
            val src = args[0] as? String ?: return@createProcessor null
            val target = args[1] as? String ?: return@createProcessor null
            val replacement = args[2] as? String ?: return@createProcessor null
            if (target.isEmpty()) null else src.replace(target, replacement)
        }
    }.withRefArgument<String>(R.string.text)
        .withValueArgument<String>(R.string.text_to_replace)
        .withValueArgument<String>(R.string.replace_with)
        .withValuesDescriber { _, map ->
            buildSpannedString {
                val target = map[1] as? String
                val replacement = map[2] as? String
                if (target != null) {
                    append(R.string.text_to_replace.str)
                    append(": ")
                    append(target.foreColored())
                }
                if (replacement != null) {
                    if (target != null) append('\n')
                    append(R.string.replace_with.str)
                    append(": ")
                    append(replacement.foreColored())
                }
            }
        }
        .withResult<String>(R.string.replaced_text)
        .hasCompositeTitle()

    /*
     * fusion 新增：读取剪贴板。主动读取 ClipboardManager 当前首项文本，
     * 与"剪切板文字改变时"事件互补（后者只能在变化瞬间捕获）。
     */
    @AppletOrdinal(0x0005)
    val readClipboard = appletOption(R.string.read_clipboard_text) {
        createProcessor { _, _ ->
            ClipboardManagerBridge.readPrimaryClipText()
        }
    }.withResult<String>(R.string.clipboard_text)
        .withHelperText(R.string.tip_read_clipboard)

    /*
     * fusion 新增：把当前窗口的无障碍树导出到文件。
     *
     * 用途是「现场校准」而非日常自动化：第三方 App 的控件结构无法靠反编译确定
     * （资源表只能证明字符串存在，不能证明它挂在哪个节点上），所以先导出一次真实
     * 的树，再据此写 containsUiObject 的子条件。三个参数都可留空，默认写到
     * 应用外部私有目录，adb pull 即可取回。
     */
    @AppletOrdinal(0x0006)
    val dumpUiTree = appletOption(R.string.dump_ui_tree) {
        DumpUiTree()
    }.withValueArgument<String>(R.string.dump_ui_tree_path, VariantArgType.TEXT_FILE_PATH)
        .withValueArgument<Int>(R.string.dump_ui_tree_max_depth, VariantArgType.INT_QUANTITY)
        .withValueArgument<Int>(R.string.dump_ui_tree_max_nodes, VariantArgType.INT_QUANTITY)
        .withResult<String>(R.string.dump_ui_tree_result)
        .withHelperText(R.string.tip_dump_ui_tree)
}