/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.states

/**
 * AT-UI-032 展开/收起状态机（纯 Kotlin，可 JVM 单测）。
 *
 * 语义：
 * - 同一时间只展开一个条目（[toggle] 展开新的会收起旧的）；
 * - 再次点同一个条目则收起；
 * - 旋转/重建后若目标行仍存在则恢复，否则回到全部收起（[restore]）。
 */
class ExpandState {

    var expandedId: String? = null
        private set

    fun isExpanded(id: String): Boolean = expandedId == id

    /** 点按某行：展开它（并收起其它），或收起当前展开行。返回新展开的 id 或 null。 */
    fun toggle(id: String): String? {
        expandedId = if (expandedId == id) null else id
        return expandedId
    }

    /** 重建后恢复：只有 [available] 里仍存在原 id 才保留，否则清零。 */
    fun restore(previous: String?, available: Collection<String>): String? {
        expandedId = previous?.takeIf { available.contains(it) }
        return expandedId
    }

    fun collapse() { expandedId = null }
}