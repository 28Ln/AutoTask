/*
 * Copyright (c) 2026. Fusion project - UI tree probe action.
 */

package top.xjunz.tasker.task.applet.action

import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import top.xjunz.tasker.app
import top.xjunz.tasker.engine.applet.base.Applet
import top.xjunz.tasker.engine.applet.base.AppletResult
import top.xjunz.tasker.engine.runtime.TaskRuntime
import top.xjunz.tasker.service.a11yAutomatorService
import java.io.File

/**
 * 把当前窗口的无障碍树导出为文本文件，用于在**真机现场**校准任务锚点。
 *
 * 存在的理由：预置任务的所有判定都依赖「某个控件在无障碍树里长什么样」——
 * 文本、类名、contentDescription、可见性、坐标。这些无法靠静态逆向确定：
 * 反编译只能证明「字符串存在于资源表」，不能证明「它被挂到了哪个节点上」。
 * 与其猜测锚点，不如让任务在真机上跑一次并把树取回来。
 *
 * 与 [top.xjunz.tasker.task.llm.NodeTreeSerializer] 的区别：
 * - 后者面向 LLM，节点上限 120、文本截断到 60 字符，会丢掉判定所需的长文本；
 * - 本类面向排查，**不做截断**，且额外输出 viewId / contentDescription /
 *   class / 可点击态 / 可见矩形，这些正是构造 `containsUiObject` 子条件所需的字段。
 *
 * 输出路径可参数化（默认写入应用外部私有目录），每次运行覆盖，避免无界增长。
 *
 * @author fusion 2026/11/7
 */
class DumpUiTree : ProbeAction() {

    /**
     * 遍历整棵树并按缩进输出。刻意不使用 StableNodeInfo：
     * 它会在构造时冻结全部子树，对币安这种深树开销大，且我们只需要一次只读扫描。
     *
     * 返回 (文本, 是否被截断)。截断必须显式告知——审计 N5：此前超限静默停止，
     * 文件看起来完整，排查时会把「没抓到」误判成「不存在」。
     */
    private fun dump(
        root: AccessibilityNodeInfo,
        maxDepth: Int,
        maxNodes: Int
    ): Pair<String, String?> {
        val sb = StringBuilder()
        var count = 0
        var truncated: String? = null

        fun walk(node: AccessibilityNodeInfo, depth: Int) {
            if (count >= maxNodes) {
                truncated = truncated ?: "节点数超过上限 $maxNodes"
                return
            }
            count++
            repeat(depth) { sb.append("  ") }
            sb.append(node.className?.toString()?.substringAfterLast('.') ?: "?")
            node.text?.let { sb.append(" text=\"").append(oneLine(it.toString())).append('"') }
            node.contentDescription?.let {
                sb.append(" desc=\"").append(oneLine(it.toString())).append('"')
            }
            node.viewIdResourceName?.let { sb.append(" id=").append(it) }
            if (node.isClickable) sb.append(" clickable")
            if (node.isEditable) sb.append(" editable")
            if (node.isScrollable) sb.append(" scrollable")
            if (!node.isEnabled) sb.append(" disabled")
            if (!node.isVisibleToUser) sb.append(" invisible")
            runCatching {
                val b = Rect()
                node.getBoundsInScreen(b)
                sb.append(" @").append(b.left).append(',').append(b.top)
                    .append('-').append(b.right).append(',').append(b.bottom)
            }
            sb.append('\n')
            if (depth >= maxDepth) {
                if (node.childCount > 0) truncated = truncated ?: "深度超过上限 $maxDepth"
                return
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                walk(child, depth + 1)
                if (count >= maxNodes) return
            }
        }
        walk(root, 0)
        return sb.toString() to truncated
    }

    private fun oneLine(s: String): String = s.replace('\n', ' ').replace('\r', ' ')

    /** 取当前前台窗口根节点：优先活动窗口，回退到 rootInActiveWindow。 */
    private fun activeRoot(): AccessibilityNodeInfo? {
        val service = a11yAutomatorService
        return service.windows.firstNotNullOfOrNull { window ->
            runCatching { window.root }.getOrNull()
        } ?: service.rootInActiveWindow
    }

    override suspend fun probe(
        runtime: TaskRuntime,
        path: String,
        maxDepth: Int,
        maxNodes: Int
    ): String? {
        val root = activeRoot()
        if (root == null) {
            Log.e(TAG, "无法获取窗口根节点：无障碍服务未绑定或当前没有活动窗口")
            return null
        }
        val (tree, truncated) = dump(root, maxDepth, maxNodes)
        val pkg = runCatching { root.packageName?.toString() }.getOrNull()
        val header = buildString {
            append("# UI tree probe\n")
            append("package=").append(pkg).append('\n')
            append("timestamp=").append(System.currentTimeMillis()).append('\n')
            append("nodes=").append(tree.lines().size).append('\n')
            // 截断标记放在头部而非尾部：文件很长时人不会翻到最后
            if (truncated != null) {
                append("TRUNCATED=").append(truncated).append('\n')
                append("note=文件不完整，调大最大深度/最大节点数后重跑\n")
            }
            append("---\n")
        }
        // 写盘失败必须抛异常，不能静默返回成功——
        // 否则运行记录显示「成功」而文件根本不存在，排查时会误判为选择器问题。
        val target = File(path)
        val parent = target.parentFile
            ?: throw IllegalStateException("导出路径没有父目录: $path")
        if (!parent.exists() && !parent.mkdirs() && !parent.exists()) {
            throw IllegalStateException("无法创建导出目录: $parent")
        }
        target.writeText(header + tree)
        check(target.length() > 0) { "导出文件为空: $target" }
        return target.absolutePath
    }

    companion object {
        /** 探针相关日志统一使用该标签，便于 `adb logcat -s DumpUiTree` 过滤。 */
        const val TAG = "DumpUiTree"

        /** 默认落盘位置：应用外部私有目录，adb 可直接 pull，无需存储权限。 */
        fun defaultPath(): String {
            val dir = app.getExternalFilesDir("probe") ?: File(app.filesDir, "probe")
            dir.mkdirs()
            return File(dir, "ui-tree.txt").absolutePath
        }
    }
}

/**
 * 探针动作基类：接收 (路径, 最大深度, 最大节点数) 三个参数，把落盘路径暴露为结果。
 *
 * 单独抽出基类，是为了让后续可能增加的「导出指定节点子树」等探针共享同一套参数语义，
 * 避免每加一个探针就复制一遍参数解析与异常处理。
 */
abstract class ProbeAction : Applet() {

    override suspend fun apply(runtime: TaskRuntime): AppletResult {
        // 参数为空串时等同于未指定：预置任务用 vs["0"]="" 表达"用默认路径"，
        // 若直接交给 File("") 会得到一个相对路径，写盘会静默落到无效位置。
        val rawPath = getArgumentOrNull(0, runtime)?.toString()?.takeIf { it.isNotBlank() }
        val path = rawPath ?: DumpUiTree.defaultPath()
        val maxDepth = (getArgumentOrNull(1, runtime) as? Number)?.toInt() ?: DEFAULT_MAX_DEPTH
        val maxNodes = (getArgumentOrNull(2, runtime) as? Number)?.toInt() ?: DEFAULT_MAX_NODES
        return try {
            val result = probe(runtime, path, maxDepth, maxNodes)
            if (result == null) AppletResult.EMPTY_FAILURE else AppletResult.succeeded(result)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            // Android 上 printStackTrace 只进 stdout，logcat 里看不到；
            // 必须走 Log.e 才能在排查时拿到真实原因。
            Log.e(DumpUiTree.TAG, "导出失败: path=$path", t)
            AppletResult.error(t)
        }
    }

    /**
     * [Applet.getArgument] 在参数缺失时抛异常；探针的三个参数都是可选的，
     * 因此这里显式做存在性检查，缺失时回退默认值。
     */
    private fun getArgumentOrNull(index: Int, runtime: TaskRuntime): Any? {
        return when {
            values.containsKey(index) -> values[index]
            references.containsKey(index) -> runCatching {
                runtime.getReferenceArgument(this, index)
            }.getOrNull()
            else -> null
        }
    }

    abstract suspend fun probe(
        runtime: TaskRuntime,
        path: String,
        maxDepth: Int,
        maxNodes: Int
    ): String?

    companion object {
        const val DEFAULT_MAX_DEPTH = 40

        /** 币安首页这类深树在 3000 节点量级，5000 足够覆盖且不会撑爆内存。 */
        const val DEFAULT_MAX_NODES = 5000
    }
}
