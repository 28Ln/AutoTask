/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.import

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 导入冲突规划单测：默认保留两者（同名进新增并改后缀）、覆盖、跳过。
 */
class TaskImporterTest {

    @Test
    fun keepBothTreatsDuplicateAsAdd() {
        val plan = TaskImporter.plan(
            localTitles = setOf("A"),
            incomingTitles = listOf("A", "B"),
            conflict = ImportConflict.KEEP_BOTH
        )
        assertEquals(listOf("A", "B"), plan.add)
        assertTrue(plan.overwrite.isEmpty())
        assertTrue(plan.skip.isEmpty())
    }

    @Test
    fun overwriteAndSkipClassifyDuplicates() {
        val overwrite = TaskImporter.plan(setOf("A"), listOf("A", "B"), ImportConflict.OVERWRITE)
        assertEquals(listOf("A"), overwrite.overwrite)
        assertEquals(listOf("B"), overwrite.add)

        val skip = TaskImporter.plan(setOf("A"), listOf("A", "B"), ImportConflict.SKIP)
        assertEquals(listOf("A"), skip.skip)
        assertEquals(listOf("B"), skip.add)
    }

    @Test
    fun duplicateIncomingTitleIsCountedOnce() {
        val plan = TaskImporter.plan(
            localTitles = emptySet(),
            incomingTitles = listOf("A", "A", "B"),
            conflict = ImportConflict.KEEP_BOTH
        )
        assertEquals(listOf("A", "B"), plan.add)
    }

    @Test
    fun importSuffixAvoidsCollisions() {
        val existing = setOf("A", "A（导入）")
        val title = TaskImporter.uniqueImportTitle("A", existing)
        assertEquals("A（导入）2", title)
    }

    @Test
    fun importSuffixFirstCollision() {
        val title = TaskImporter.uniqueImportTitle("A", setOf("A"))
        assertEquals("A（导入）", title)
    }
}