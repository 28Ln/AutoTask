/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.states

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AT-UI-032 展开/收起只允许一个展开；旋转恢复有明确规则。 */
class ExpandStateTest {

    @Test
    fun toggleExpandsOneAndCollapsesOther() {
        val s = ExpandState()
        assertEquals("a", s.toggle("a"))
        assertTrue(s.isExpanded("a"))
        assertEquals("b", s.toggle("b"))
        assertTrue(s.isExpanded("b"))
        assertFalse(s.isExpanded("a"))
    }

    @Test
    fun toggleSameCollapses() {
        val s = ExpandState()
        s.toggle("a")
        assertNull(s.toggle("a"))
        assertFalse(s.isExpanded("a"))
    }

    @Test
    fun restoreKeepsExistingOnly() {
        val s = ExpandState()
        s.toggle("a")
        assertEquals("a", s.restore("a", listOf("a", "b")))
        assertNull(s.restore("a", listOf("b")))
    }

    @Test
    fun collapseClears() {
        val s = ExpandState()
        s.toggle("a")
        s.collapse()
        assertNull(s.expandedId)
    }
}