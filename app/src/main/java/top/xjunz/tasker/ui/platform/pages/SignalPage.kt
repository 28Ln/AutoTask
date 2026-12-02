/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.task.signal.IncomingSignal
import top.xjunz.tasker.task.signal.SignalHub
import top.xjunz.tasker.task.signal.SignalPayload
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.data.SignalStatus
import top.xjunz.tasker.ui.platform.sheet.PlatformSheet

/**
 * AT-UI-015 SignalHub：endpoint / token 掩码与复制 / 发送测试信号 /
 * 最近 10 条状态 / 默认回环与局域网安全边界 / 接口文档入口。
 *
 * 测试信号只入队、绝不触发真实下单：binance 分组仅在 confirmRequired 时排队，
 * 本页不提供绕过确认的路径。
 */
class SignalPage(
    private val host: PlatformPageHost,
    private val kit: PlatformPageKit = PlatformPageKit(host.hostContext())
) : LinearLayout(host.hostContext()), PageBound {

    init {
        orientation = VERTICAL
    }


    private var state: PlatformUiState? = null

    fun render(s: PlatformUiState) {
        state = s
        rebuild()
    }

    override fun bind(state: PlatformUiState?) {
        if (state == null) renderError { host.reload() } else render(state)
    }

    fun renderError(retry: () -> Unit) {
        removeAllViews()
        state = null
        addView(kit.header(R.string.autotask_route_signal, R.string.autotask_subpage_signal_intro))
        addView(kit.errorState(
            host.hostContext().getString(R.string.autotask_logs_error_title),
            host.hostContext().getString(R.string.autotask_logs_error_body),
            retry
        ))
    }

    private fun rebuild() {
        removeAllViews()
        val ctx = host.hostContext()
        val s = state
        val running = s?.signal?.running == true
        val endpoint = "http://127.0.0.1:${s?.signal?.port ?: Preferences.signalPort}/signal"

        addView(kit.header(R.string.autotask_route_signal, R.string.autotask_subpage_signal_intro))

        // 说明横幅。
        addView(kit.card(
            ctx.getString(R.string.autotask_sig_banner_title),
            ctx.getString(R.string.autotask_sig_banner_body),
            stroke = R.color.autotask_accent_line,
            fill = R.color.autotask_accent_soft
        ) { }, kit.cardParams(10))

        // endpoint 卡。
        addView(kit.card(ctx.getString(R.string.autotask_sig_endpoint), ctx.getString(R.string.autotask_sig_endpoint_meta)) {
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Mono)
                text = endpoint
                setPadding(0, kit.dp(6), 0, 0)
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, kit.dp(8), 0, 0)
                addView(kit.button(R.string.autotask_sig_copy, primary = true) { copyText(endpoint, R.string.autotask_sig_copied) })
                addView(kit.outlineButton(R.string.autotask_sig_test) { openTestDialog() })
            })
        }, kit.cardParams(10))

        // token 掩码 + 复制。
        addView(kit.card(ctx.getString(R.string.autotask_sig_token), null) {
            val token = Preferences.signalToken
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Mono)
                text = if (token.isBlank()) ctx.getString(R.string.autotask_sig_token_empty) else ctx.getString(R.string.autotask_sig_token_masked)
                setTextColor(kit.color(R.color.autotask_text_2))
                setPadding(0, kit.dp(6), 0, 0)
            })
            if (token.isNotBlank()) {
                addView(kit.outlineButton(R.string.autotask_sig_token_copy) {
                    PlatformSheet.show(
                        ctx,
                        ctx.getString(R.string.autotask_sig_token),
                        ctx.getString(R.string.autotask_sig_token_confirm),
                        primaryLabel = ctx.getString(R.string.autotask_sig_token_copy),
                        onPrimary = { copyText(token, R.string.autotask_sig_token_copied) },
                        secondaryLabel = ctx.getString(R.string.autotask_action_cancel),
                        risk = true
                    )
                })
            }
        }, kit.cardParams(8))

        // 开关。
        addView(kit.switchRow(
            ctx.getString(R.string.autotask_route_signal),
            if (running) ctx.getString(R.string.autotask_sig_running) else ctx.getString(R.string.autotask_sig_stopped),
            Preferences.signalEnabled
        ) { value ->
            Preferences.signalEnabled = value
            SignalHub.restartIfEnabled(ctx)
            host.reload()
        }, kit.cardParams(8))

        // D12：运行计数面板（只显示进程内累计，不伪造持久化）。
        val metrics = SignalHub.metricsSnapshot()
        addView(kit.card("运行计数", "RECEIVED / HIT / DENIED / DROPPED") {
            addView(kit.body(
                "接收 ${metrics.received} · 命中 ${metrics.hit} · 拒绝 ${metrics.denied} · " +
                    "忙丢弃 ${metrics.droppedBusy} · 队列丢弃 ${metrics.droppedQueue} · " +
                    "确认 ${metrics.confirmed} · 执行器不可用 ${metrics.executorDown}"
            ))
        }, kit.cardParams(8))

        // 最近信号。
        addView(kit.sectionTitle(R.string.autotask_sig_recent, "LAST 10"), kit.cardParams(6))
        val records = s?.signal?.recent.orEmpty()
        if (records.isEmpty()) {
            addView(kit.body(ctx.getString(R.string.autotask_sig_recent_none)), kit.cardParams(2))
        } else {
            addView(kit.card("", null) {
                records.forEach { rec ->
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, kit.dp(4), 0, kit.dp(4))
                        addView(TextView(context).apply {
                            setTextAppearance(R.style.AutoTask_Text_Micro)
                            text = kit.formatTime(rec.ts, "HH:mm")
                            setTextColor(kit.color(R.color.autotask_text_3))
                            setPadding(0, 0, kit.dp(10), 0)
                        })
                        addView(TextView(context).apply {
                            setTextAppearance(R.style.AutoTask_Text_BodySmall)
                            text = rec.group + " · " + rec.signal
                            layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        addView(TextView(context).apply {
                            setTextAppearance(R.style.AutoTask_Text_Micro)
                            text = when (rec.status) {
                                SignalStatus.ACCEPTED -> ctx.getString(R.string.autotask_sig_state_accepted)
                                SignalStatus.QUEUED -> ctx.getString(R.string.autotask_sig_state_queued)
                                SignalStatus.REJECTED -> ctx.getString(R.string.autotask_sig_state_rejected)
                            }
                            setTextColor(
                                when (rec.status) {
                                    SignalStatus.ACCEPTED -> kit.color(R.color.autotask_green)
                                    SignalStatus.QUEUED -> kit.color(R.color.autotask_amber)
                                    SignalStatus.REJECTED -> kit.color(R.color.autotask_red)
                                }
                            )
                        })
                    })
                }
            }, kit.cardParams(2))
        }

        // 安全边界。
        addView(kit.sectionTitle(R.string.autotask_sig_boundary, "LOCAL ONLY"), kit.cardParams(6))
        addView(kit.card("", null) {
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_sig_boundary_body)
                setTextColor(kit.color(R.color.autotask_text_2))
            })
            addView(kit.note(ctx.getString(R.string.autotask_sig_lan_hint)))
        }, kit.cardParams(2))

        // 接口。
        addView(kit.sectionTitle(R.string.autotask_sig_api, "DOCS"), kit.cardParams(6))
        addView(kit.clickableRow(ctx.getString(R.string.autotask_sig_api_signal), ctx.getString(R.string.autotask_sig_api_signal_desc), "DOC →") {
            host.toast(ctx.getString(R.string.autotask_sig_api_signal))
        }, kit.cardParams(2))
        addView(kit.clickableRow(ctx.getString(R.string.autotask_sig_api_poll), ctx.getString(R.string.autotask_sig_api_poll_desc), "DOC →") {
            host.toast(ctx.getString(R.string.autotask_sig_api_poll))
        }, kit.cardParams(2))
        addView(kit.clickableRow(ctx.getString(R.string.autotask_sig_api_health), ctx.getString(R.string.autotask_sig_api_health_desc), "DOC →") {
            host.toast(ctx.getString(R.string.autotask_sig_api_health))
        }, kit.cardParams(2))
    }

    private fun openTestDialog() {
        val ctx = host.hostContext()
        if (!SignalHub.isRunning) {
            host.toast(ctx.getString(R.string.autotask_sig_test_need_running))
            return
        }
        val input = EditText(ctx).apply {
            hint = "GROUP（如 binance / test）"
            setText("test")
            isSingleLine = true
            setPadding(kit.dp(12), kit.dp(8), kit.dp(12), kit.dp(8))
            background = androidx.core.content.ContextCompat.getDrawable(
                ctx,
                R.drawable.bg_autotask_task_row
            )
        }
        PlatformSheet.showActions(
            ctx,
            ctx.getString(R.string.autotask_sig_test_title),
            ctx.getString(R.string.autotask_sig_test_body),
            listOf(
                PlatformSheet.Action(ctx.getString(R.string.autotask_action_cancel)) {},
                PlatformSheet.Action(ctx.getString(R.string.autotask_sig_test), primary = true) {
                    val group = input.text.toString().trim().ifBlank { "test" }
                    sendTest(group)
                }
            ),
            content = input
        )
    }

    private fun sendTest(group: String) {
        val ctx = host.hostContext()
        host.pageScope().launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // 测试信号固定 signal=TEST，进入真实队列；binance 组在 confirmRequired 时
                    // 只会排队等待人工确认，绝不绕过确认直接下单。
                    SignalHub.onSignal(
                        IncomingSignal(
                            group = group,
                            signal = "TEST",
                            params = SignalPayload.parse("{\"params\":{\"note\":\"ui-test-signal\"}}")
                        )
                    )
                }
            }
            result.onFailure {
                host.toast(ctx.getString(R.string.autotask_tpl_install_failed, it.localizedMessage ?: "?"))
            }
            result.onSuccess {
                host.toast(ctx.getString(R.string.autotask_sig_test_result, group))
                host.reload()
            }
        }
    }

    private fun copyText(text: String, @androidx.annotation.StringRes toastRes: Int) {
        val cm = host.hostContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("autotask", text))
        host.toast(host.hostContext().getString(toastRes))
    }
}