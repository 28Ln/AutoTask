/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.navigation

import androidx.annotation.StringRes
import top.xjunz.tasker.R
import java.net.URI

/**
 * 14 个平台路由：4 个一级 tab + 10 个二级/三级子页。
 *
 * [tabIndex] 是子页关闭后应回到的一级页；一级页自身的 index 与 [tabIndex] 相同。
 */
enum class PlatformRoute(
    val key: String,
    @StringRes val titleRes: Int,
    val tabIndex: Int,
    val primary: Boolean
) {
    HOME("home", R.string.autotask_home, 0, true),
    TASKS("tasks", R.string.autotask_tasks, 1, true),
    DETAIL("detail", R.string.autotask_route_detail, 1, false),
    EDITOR("editor", R.string.autotask_route_editor, 1, false),
    TEMPLATES("templates", R.string.autotask_templates, 2, true),
    TOOLS("tools", R.string.autotask_tools, 3, true),
    INBOX("inbox", R.string.autotask_route_inbox, 0, false),
    LOGS("logs", R.string.autotask_route_logs, 3, false),
    RUN("run", R.string.autotask_route_run, 3, false),
    SETTINGS("settings", R.string.autotask_route_settings, 3, false),
    PERMISSIONS("permissions", R.string.autotask_route_permissions, 3, false),
    SIGNAL("signal", R.string.autotask_route_signal, 3, false),
    LLM("llm", R.string.autotask_route_llm, 3, false),
    SYSTEM("system", R.string.autotask_route_system, 3, false);

    val isSubpage: Boolean get() = !primary

    companion object {
        private val byKey = entries.associateBy { it.key }

        fun from(value: String?): PlatformRoute? =
            value?.let { byKey[it] ?: entries.firstOrNull { route -> route.name == it } }

        fun tabIndexFor(value: String?): Int? = from(value)?.tabIndex

        fun subpageRoutes(): List<PlatformRoute> = entries.filter { it.isSubpage }
    }
}

data class PlatformRouteTarget(val route: PlatformRoute, val id: String? = null)

/**
 * `autotask://tasks/{id}`、`autotask://run/{traceId}`、`autotask://inbox`。
 *
 * 用 java.net.URI 解析而不是 android.net.Uri，便于 JVM 单测覆盖深链契约。
 */
object PlatformDeepLinks {

    const val SCHEME = "autotask"
    const val EXTRA_ROUTE = "platform_route"
    const val EXTRA_ID = "platform_route_id"

    fun parse(raw: String?): PlatformRouteTarget? {
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        if (uri.scheme != SCHEME) return null
        val segments = uri.path
            ?.trim('/')
            ?.split('/')
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val id = segments.firstOrNull()
        val route = when (uri.host) {
            "tasks" -> if (id == null) PlatformRoute.TASKS else PlatformRoute.DETAIL
            "run" -> if (id == null) PlatformRoute.LOGS else PlatformRoute.RUN
            "inbox" -> PlatformRoute.INBOX
            else -> null
        } ?: return null
        return PlatformRouteTarget(route, id)
    }
}
