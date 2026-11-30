/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.states

/**
 * AT-UI-021 运行存活判定（纯 Kotlin，可 JVM 单测）。
 *
 * 进程被杀后 [top.xjunz.tasker.ui.platform.data.RunItem.running] 仍可能为 true
 * （快照未收尾）。用“最后更新时间”判定是否卡死：超过 [STALE_MS] 仍无推进即视为中断，
 * 界面显示「已中断 · 继续 / 标记失败」而不是假装在跑。
 */
object RunLiveness {

    /** 5 分钟无推进即视为中断（长任务也可能久跑，所以阈值偏宽松，只用于“存活”判断）。 */
    const val STALE_MS: Long = 5 * 60 * 1000

    enum class State { DONE_OK, DONE_FAIL, ACTIVE, INTERRUPTED }

    fun classify(running: Boolean, successful: Boolean, startedAt: Long, endedAt: Long, now: Long): State = when {
        running && now - startedAt > STALE_MS -> State.INTERRUPTED
        running -> State.ACTIVE
        successful -> State.DONE_OK
        else -> State.DONE_FAIL
    }
}