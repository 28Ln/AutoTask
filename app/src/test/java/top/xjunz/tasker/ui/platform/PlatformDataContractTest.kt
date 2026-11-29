/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.xjunz.tasker.engine.task.TaskSnapshot
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.ui.platform.data.InboxItem
import top.xjunz.tasker.ui.platform.data.LlmState
import top.xjunz.tasker.ui.platform.data.RunItem
import top.xjunz.tasker.ui.platform.data.RunRepository
import top.xjunz.tasker.ui.platform.data.ServiceState
import top.xjunz.tasker.ui.platform.data.SignalState
import top.xjunz.tasker.ui.platform.data.TaskItem
import top.xjunz.tasker.ui.platform.data.TaskRepository
import top.xjunz.tasker.ui.platform.data.TaskType
import top.xjunz.tasker.ui.platform.data.TemplatePackageItem
import top.xjunz.tasker.ui.platform.data.TemplateRisk
import top.xjunz.tasker.ui.platform.navigation.PlatformDeepLinks
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute

class PlatformDataContractTest {

    private fun task(id: String, enabled: Boolean = false, type: TaskType = TaskType.RESIDENT) =
        TaskItem(
            id = id,
            checksum = id.hashCode().toLong(),
            title = "任务-$id",
            description = null,
            group = null,
            type = type,
            enabled = enabled,
            preload = false,
            updatedAt = 0L
        )

    private fun run(id: String, running: Boolean) = RunItem(
        id = id,
        taskId = "t1",
        taskTitle = "任务",
        startedAt = 0L,
        endedAt = if (running) -1L else 1L,
        successful = !running,
        running = running,
        durationMs = if (running) null else 1L,
        log = null
    )

    private fun state(
        tasks: List<TaskItem> = emptyList(),
        runs: List<RunItem> = emptyList(),
        inbox: List<InboxItem> = emptyList()
    ) = PlatformUiState(
        loadedAt = 0L,
        tasks = tasks,
        runs = runs,
        inbox = inbox,
        service = ServiceState(false, "unknown", false, 8765),
        templates = emptyList(),
        signal = SignalState(false, false, 8765, emptyList(), emptyMap()),
        llm = LlmState(false, "", "", false)
    )

    @Test
    fun `inbox ttl is derived from queued time`() {
        val item = InboxItem(
            id = "g:1:s",
            taskId = "t1",
            taskTitle = "任务",
            group = "默认",
            signal = "UP",
            amount = "5",
            queuedAt = 1000L,
            expiresAt = 1000L + 300_000L
        )
        assertFalse(item.isExpired(now = 300_999L))
        assertTrue(item.isExpired(now = 301_000L))
        assertEquals(0L, item.remainingMs(now = 400_000L))
    }

    @Test
    fun `task repository maps metadata without touching storage`() {
        val metadata = XTask.Metadata(
            title = "签到",
            taskType = XTask.TYPE_ONESHOT,
            description = "每天签到",
            checksum = 123L,
            group = "日常",
            isPreload = true,
            modificationTimestamp = 42L
        )
        val item = TaskRepository().projectMetadata(metadata, enabled = true)
        assertEquals("签到", item.title)
        assertEquals("每天签到", item.description)
        assertEquals("日常", item.group)
        assertEquals(TaskType.ONESHOT, item.type)
        assertTrue(item.enabled)
        assertTrue(item.preload)
        assertEquals(42L, item.updatedAt)
    }

    @Test
    fun `run repository projects snapshot without touching storage`() {
        val running = TaskSnapshot(
            id = "",
            checksum = 1L,
            startTimestamp = 100L,
            endTimestamp = -1L,
            isSuccessful = false,
            log = "step 1"
        )
        val runningItem = RunRepository().projectSnapshot("abc1234", "任务", running)
        assertEquals("abc1234-100", runningItem.id)
        assertTrue(runningItem.running)
        assertEquals(null, runningItem.durationMs)
        assertEquals("step 1", runningItem.log)

        val done = TaskSnapshot("r2", 1L, 100L, 150L, true, "ok")
        val doneItem = RunRepository().projectSnapshot("abc1234", "任务", done)
        assertEquals(50L, doneItem.durationMs)
        assertTrue(doneItem.successful)
        assertFalse(doneItem.running)
    }

    @Test
    fun `ui state counts only enabled tasks and running runs`() {
        val ui = state(
            tasks = listOf(
                task("a", enabled = true),
                task("b", enabled = false),
                task("c", enabled = true, type = TaskType.ONESHOT)
            ),
            runs = listOf(run("r1", true), run("r2", true), run("r3", false))
        )
        assertEquals(2, ui.enabledTaskCount)
        assertEquals(1, ui.residentTaskCount)
        assertEquals(2, ui.activeRunCount)
    }

    @Test
    fun `template package availability comes from real task count`() {
        val empty = TemplatePackageItem(
            "wechat", "PK-02", "微信自动化", "朋友圈", TemplateRisk.MEDIUM,
            emptyList(), emptyList(), "未内置"
        )
        val event = TemplatePackageItem(
            "event_contract", "PK-03", "事件合约", "导航", TemplateRisk.HIGH,
            listOf("HIGH RISK"), listOf("BN-UP", "BN-DOWN"), "presets.xtsks",
            assetFile = "presets.xtsks"
        )
        assertFalse(empty.available)
        assertTrue(event.available)
        assertEquals(2, event.taskCount)
        assertFalse(empty.installable)
        assertTrue(event.installable)
    }

    @Test
    fun `run repository ignores tasks not registered with local manager`() {
        val unregistered = XTask().apply {
            metadata = XTask.Metadata(title = "未启用", taskType = XTask.TYPE_ONESHOT, checksum = 9L)
        }
        assertEquals(0, RunRepository().load(listOf(unregistered)).size)
    }

    @Test
    fun `route map covers fourteen unique routes`() {
        assertEquals(14, PlatformRoute.values().size)
        assertEquals(4, PlatformRoute.values().count { it.primary })
        assertEquals(10, PlatformRoute.subpageRoutes().size)
        assertEquals(14, PlatformRoute.values().map { it.key }.toSet().size)
        assertEquals(1, PlatformRoute.TASKS.tabIndex)
        assertEquals(3, PlatformRoute.TOOLS.tabIndex)
        assertEquals(0, PlatformRoute.INBOX.tabIndex)
    }

    @Test
    fun `deep links resolve task run and inbox`() {
        val task = PlatformDeepLinks.parse("autotask://tasks/abc123")
        assertEquals(PlatformRoute.DETAIL, task?.route)
        assertEquals("abc123", task?.id)

        val run = PlatformDeepLinks.parse("autotask://run/abc-100")
        assertEquals(PlatformRoute.RUN, run?.route)
        assertEquals("abc-100", run?.id)

        val inbox = PlatformDeepLinks.parse("autotask://inbox")
        assertEquals(PlatformRoute.INBOX, inbox?.route)
        assertEquals(null, inbox?.id)

        assertEquals(PlatformRoute.TASKS, PlatformDeepLinks.parse("autotask://tasks")?.route)
        assertEquals(null, PlatformDeepLinks.parse("https://example.com/inbox"))
        assertEquals(null, PlatformDeepLinks.parse(null))
    }

    @Test
    fun `run mode routes resident to toggle and oneshot to assistant`() {
        val resident = XTask().apply {
            metadata = XTask.Metadata(title = "常驻", taskType = XTask.TYPE_RESIDENT, checksum = 1L)
        }
        val oneshot = XTask().apply {
            metadata = XTask.Metadata(title = "单次", taskType = XTask.TYPE_ONESHOT, checksum = 2L)
        }
        assertEquals(TaskRunMode.TOGGLE_RESIDENT, TaskCommandController.resolveRunMode(resident))
        assertEquals(TaskRunMode.ONESHOT_ASSISTANT, TaskCommandController.resolveRunMode(oneshot))
    }
}
