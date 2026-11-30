/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AT-UI-028：路由/深链契约（纯 JVM，覆盖 14 路由、tab 映射、3 深链、非法输入）。
 * 对应 G4 Gate「14 routes reachable」的代码级证明。
 */
class PlatformRouteTest {

    @Test
    fun exactly14RoutesWith4Primary() {
        assertEquals(14, PlatformRoute.entries.size)
        assertEquals(4, PlatformRoute.entries.count { it.primary })
        assertEquals(10, PlatformRoute.subpageRoutes().size)
    }

    @Test
    fun primaryTabIndices() {
        assertEquals(0, PlatformRoute.tabIndexFor("home"))
        assertEquals(1, PlatformRoute.tabIndexFor("tasks"))
        assertEquals(2, PlatformRoute.tabIndexFor("templates"))
        assertEquals(3, PlatformRoute.tabIndexFor("tools"))
        // 子页回到所属 tab
        assertEquals(1, PlatformRoute.tabIndexFor("detail"))
        assertEquals(3, PlatformRoute.tabIndexFor("settings"))
    }

    @Test
    fun fromAcceptsKeyAndEnumName() {
        assertEquals(PlatformRoute.HOME, PlatformRoute.from("home"))
        assertEquals(PlatformRoute.INBOX, PlatformRoute.from("INBOX"))
        assertNull(PlatformRoute.from("nope"))
        assertNull(PlatformRoute.from(null))
    }

    @Test
    fun deepLinkTasksWithAndWithoutId() {
        assertEquals(PlatformRoute.TASKS, PlatformDeepLinks.parse("autotask://tasks")?.route)
        val withId = PlatformDeepLinks.parse("autotask://tasks/2a7be13")
        assertEquals(PlatformRoute.DETAIL, withId?.route)
        assertEquals("2a7be13", withId?.id)
    }

    @Test
    fun deepLinkRunAndInbox() {
        assertEquals(PlatformRoute.LOGS, PlatformDeepLinks.parse("autotask://run")?.route)
        val run = PlatformDeepLinks.parse("autotask://run/trace-9")
        assertEquals(PlatformRoute.RUN, run?.route)
        assertEquals("trace-9", run?.id)
        assertEquals(PlatformRoute.INBOX, PlatformDeepLinks.parse("autotask://inbox")?.route)
    }

    @Test
    fun deepLinkRejectsWrongSchemeAndHost() {
        assertNull(PlatformDeepLinks.parse("https://tasks/1"))
        assertNull(PlatformDeepLinks.parse("autotask://unknown"))
        assertNull(PlatformDeepLinks.parse(null))
        assertNull(PlatformDeepLinks.parse("not a uri"))
    }

    @Test
    fun subpageRoutesAreNotPrimary() {
        assertTrue(PlatformRoute.subpageRoutes().all { !it.primary })
    }
}