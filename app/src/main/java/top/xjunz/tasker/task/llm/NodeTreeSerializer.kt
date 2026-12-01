/*
 * Copyright (c) 2026. Fusion project - node tree serializer for LLM perception.
 */

package top.xjunz.tasker.task.llm

import android.graphics.Rect
import top.xjunz.tasker.task.inspector.StableNodeInfo

/**
 * 把 [StableNodeInfo] 冻结快照序列化为 LLM 可读的紧凑缩进文本。
 *
 * 输出格式：
 * `[12] Button "确定" @540,960 [clickable]`
 * 坐标为节点中心点（屏幕坐标），LLM 可直接将其作为点击坐标返回。
 *
 * 过滤规则：跳过无文本且不可点击的纯容器；文本截断防 token 爆炸。
 *
 * @author fusion 2026/11/1
 */
object NodeTreeSerializer {

    private const val MAX_NODES = 120
    private const val MAX_TEXT_LEN = 60

    /**
     * D11：控件树原文来自第三方界面，必须标记为“不可信数据”，
     * 不能让模型把页面里的“忽略以上指令”当成系统指令执行。
     */
    fun asUntrustedDataBlock(tree: String): String {
        val safe = tree.replace("</UNTRUSTED_SCREEN_DATA>", "<\\/UNTRUSTED_SCREEN_DATA>")
        return "<UNTRUSTED_SCREEN_DATA>\n" + safe + "\n</UNTRUSTED_SCREEN_DATA>"
    }

    fun serialize(root: StableNodeInfo, maxNodes: Int = MAX_NODES, global: Rect = Rect(0, 0, Int.MAX_VALUE, Int.MAX_VALUE)): String {
        val sb = StringBuilder()
        var count = 0
        fun walk(node: StableNodeInfo, depth: Int) {
            if (count >= maxNodes) return
            val caption = node.caption?.toString()
            // caption 恒非空（回退为类名），取"短类名"判断是否为可略过的纯容器
            val shortCls = node.shortClassName ?: "Node"
            val text = if (caption != shortCls) caption?.take(MAX_TEXT_LEN) else null
            val clickable = node.source.isClickable
            if (text != null || clickable) {
                sb.append('[').append(count).append(']')
                repeat(depth) { sb.append("  ") }
                sb.append(' ').append(shortCls)
                if (text != null) sb.append(" \"").append(text).append('"')
                runCatching {
                    val b = node.getVisibleBoundsIn(global)
                    sb.append(" @").append((b.left + b.right) / 2).append(',').append((b.top + b.bottom) / 2)
                }
                if (clickable) sb.append(" [clickable]")
                sb.append('\n')
                count++
            }
            for (child in node.children) {
                walk(child, depth + 1)
                if (count >= maxNodes) return
            }
        }
        walk(root, 0)
        return sb.toString().trimEnd()
    }
}
