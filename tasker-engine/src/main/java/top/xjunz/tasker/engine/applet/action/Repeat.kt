/*
 * Copyright (c) 2023 xjunz. All rights reserved.
 */

package top.xjunz.tasker.engine.applet.action

import top.xjunz.tasker.engine.applet.base.AppletResult
import top.xjunz.tasker.engine.applet.base.Loop
import top.xjunz.tasker.engine.runtime.Referent
import top.xjunz.tasker.engine.runtime.TaskRuntime

/**
 * @author xjunz 2022/12/04
 */
class Repeat : Loop(), Referent {

    override val isRepetitive: Boolean = true

    private val count by lazy {
        values[0] as Int
    }

    override fun getReferredValue(which: Int, runtime: TaskRuntime): Any? {
        return when (which) {
            0 -> this
            1 -> currentCount
            2 -> currentCount.toString()
            else -> super.getReferredValue(which, runtime)
        }
    }

    override fun staticCheckMyself(): Int {
        // 次数须为正整数，或 0/-1 表示无限循环
        val count = values[0] as? Int
        check(count != null && count >= -1) {
            "Repeat count must be specified! Use 0 or -1 for infinite loop."
        }
        return super.staticCheckMyself()
    }

    override fun onPrepareApply(runtime: TaskRuntime) {
        super.onPrepareApply(runtime)
        runtime.registerReferent(this)
    }

    /**
     * 是否为无限循环：次数为 0 或 -1 时不设上限，一直循环直到 [shouldBreak]
     * 或任务被取消（协程取消由 [TaskRuntime.ensureActive] 在子流程中传播）。
     */
    private val isInfinite: Boolean
        get() = count <= 0

    override suspend fun applyFlow(runtime: TaskRuntime): AppletResult {
        if (isInfinite) {
            // 无限循环：没有固定上限，依赖 Break 退出或任务取消终止
            while (true) {
                runtime.ensureActive()
                currentCount++
                super.applyFlow(runtime)
                if (shouldBreak) break
            }
        } else {
            for (i in 0 until count) {
                currentCount = i + 1
                super.applyFlow(runtime)
                if (shouldBreak) break
            }
        }
        return AppletResult.EMPTY_SUCCESS
    }

}