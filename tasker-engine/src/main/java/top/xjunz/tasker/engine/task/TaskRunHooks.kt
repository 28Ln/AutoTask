/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * Engine-side completion hook. The engine must not depend on app storage,
 * so it only exposes a callback; the app wires it to RunStore at startup.
 */

package top.xjunz.tasker.engine.task

object TaskRunHooks {

    /**
     * Called once per finished snapshot, after `closeLog()` and before the
     * in-memory snapshot is trimmed. Implementations must be fast and must not
     * mutate the task/snapshot.
     */
    @Volatile
    var onRunFinished: ((XTask, TaskSnapshot) -> Unit)? = null
}
