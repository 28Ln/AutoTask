/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * Central defaults for endpoints, ports, limits and feature flags.
 * Runtime values still live in Preferences; this file only owns defaults.
 */

package top.xjunz.tasker.core

object AppConfig {

    object Llm {
        const val DEFAULT_BASE_URL = "http://127.0.0.1:11434/v1"
        const val DEFAULT_MODEL = "qwen2.5vl:7b"
        const val DEFAULT_TEMPERATURE = 0.2
        const val DEFAULT_MAX_TOKENS = 1024
    }

    object Signal {
        const val DEFAULT_PORT = 8765
        const val DEFAULT_POLL_TIMEOUT_SECONDS = 10L
        const val MAX_POLL_TIMEOUT_SECONDS = 60L
        const val RATE_WINDOW_MS = 60_000L
        const val RATE_LIMIT_PER_GROUP = 30
        const val MAX_PENDING_PER_GROUP = 32
        const val IDEMPOTENCY_TTL_MS = 10 * 60 * 1000L
        const val MAX_BODY_BYTES = 64 * 1024
        const val MAX_LAST_SIGNAL_GROUPS = 32
    }

    object Platform {
        /** Feature flag for the new 4-tab shell; old 5-tab stays as rollback. */
        const val UI_PLATFORM_V2_DEFAULT = false
    }

    object Inbox {
        /** 待确认高风险动作在收件箱的保留窗口；过期后不再展示。 */
        const val PENDING_TTL_MS = 5 * 60 * 1000L
    }

    object Diagnostics {
        const val TAG = "AutoTask"
        const val LOG_RETENTION_DAYS = 7
        const val LOG_MAX_ENTRIES = 2_000
        const val SNAPSHOT_RETENTION_DAYS = 30
    }
}
