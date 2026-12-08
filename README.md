# AutoTask · fusion

> 一款基于 **无障碍服务 / Shizuku** 的 Android 自动化平台，在原版 [AutoTask](https://github.com/xjunz/AutoTask) 基础上扩展了任务分组、模板包、SignalHub、风控闸门与 LLM 决策。**事件合约只是其中一个高风险模板包，不是平台本体。**

> **唯一事实入口：`docs/00-canon/INDEX.md`。** README 只作介绍；蓝图、真值、债务、进度以 `docs/00-canon/` 为准。

<p>
<img alt="minSdk" src="https://img.shields.io/badge/minSdk-24-3DDC84">
<img alt="targetSdk" src="https://img.shields.io/badge/targetSdk-36-3DDC84">
<img alt="kotlin" src="https://img.shields.io/badge/Kotlin-2.1.0-7F52FF">
<img alt="license" src="https://img.shields.io/badge/license-Apache--2.0-blue">
</p>

---

## 目录

- [这是什么](#这是什么)
- [核心能力](#核心能力)
- [架构](#架构平台分层与-signalhub-子系统)
- [事件合约模板包：SignalHub 高风险示例](#事件合约模板包signalhub-高风险示例)
- [HTTP 接口](#http-接口)
- [构建](#构建)
- [目录结构](#目录结构)
- [测试与门禁](#测试与门禁)
- [已知限制](#已知限制)
- [License](#license)

---

## 截图

| 亮色 | 暗色 |
|---|---|
| <img src="app/screenshots/Screenshot_light_1.png" width="220"> | <img src="app/screenshots/Screenshot_night_1.png" width="220"> |
| <img src="app/screenshots/Screenshot_light_2.png" width="220"> | <img src="app/screenshots/Screenshot_night_2.png" width="220"> |

---

## 这是什么

AutoTask 把「手机上重复的点按」抽象成一棵可序列化的 **applet 树**（`.xtsk` JSON），由引擎解释执行。一次任务由若干 applet 组成：条件判断（`if`/`when`）、动作（`click`/`setText`）、流程控制（`do`/`then`/`else`）、事件订阅（`signalReceived`）等。

执行器有两条路径，共用同一套任务定义：

| 模式 | 实现 | 权限来源 |
|---|---|---|
| 辅助功能 | `A11yAutomatorService` | 系统无障碍服务 |
| Shizuku | `ShizukuAutomatorService` | Shizuku 授予的 `UiAutomation` |

> **注意**：Android 全局只能注册一个 `UiAutomation`。AutoTask 服务激活时，其他依赖 `UiAutomation` 的工具（自动化测试、Thanox 等）会注册失败。反之亦然。

### fusion 分支新增了什么

| 能力 | 说明 |
|---|---|
| **信号中心** | 内置 HTTP 服务，外部系统 `POST /signal` 即可触发常驻任务 |
| **任务分组** | 任务可归属分组（如 `binance`），信号按分组路由 |
| **风控闸门** | 分组级冷却窗口 / 每小时预算 / 执行前人工确认 |
| **LLM 决策** | 截图 + 控件树交给模型，返回动作序列执行；含敏感界面拦截 |
| **控件树导出** | 把当前界面完整无障碍树写文件，用于真机校准选择器 |
| **硬件动作** | 手电筒 / 音量 / 铃声 |

---

## 核心能力

### 1. Applet 任务引擎

约 **183 个内置 applet**，按注册表分组：

| 注册表 | 数量 | 用途 |
|---|---:|---|
| `UiObjectCriterionRegistry` | 25 | 控件条件（文本/类名/id/可点击/父子/第 N 个…） |
| `UiObjectActionRegistry` | 17 | 控件动作（点击/长按/滑动/设置文本/滚动…） |
| `EventCriterionRegistry` | 23 | 事件条件（亮屏/充电/装包/通知/信号…） |
| `BootstrapOptionRegistry` | 33 | 流程骨架（root/when/if/do/then/else/preload/waitFor…） |
| `ControlActionRegistry` | 11 | 控制流（停止/重试/循环/暂停…） |
| `TimeCriterionRegistry` | 10 | 时间条件 |
| `GlobalActionRegistry` | 9 | 全局动作 |
| `ApplicationActionRegistry` | 7 | 应用启动/停止等 |
| `TextActionRegistry` | 7 | 文本/剪贴板/**控件树导出** |
| `TextCriterionRegistry` | 6 | 文本条件 |
| `ApplicationCriterionRegistry` | 6 | 应用条件 |
| `HardwareActionRegistry` | 5 | 硬件动作 |
| `GlobalCriterionRegistry` | 4 | 全局条件 |
| `NetworkCriterionRegistry` | 4 | 网络条件 |
| `FileActionRegistry` | 3 | 文件动作 |
| `GestureActionRegistry` | 3 | 手势 |
| `UiObjectFlowRegistry` | 3 | 控件遍历 |
| `ShellCmdActionRegistry` | 2 | Shell |
| `SignalCriterionRegistry` | 2 | **信号条件（fusion）** |
| `LLMActionRegistry` | 2 | **LLM 决策（fusion）** |
| `VibrationActionRegistry` | 1 | 振动 |

### 2. 两种任务类型

| 类型 | 触发方式 | UI 操作 |
|---|---|---|
| **常驻任务**（`ty:0`） | 系统事件 / 平台信号 | 启用 / 禁用 |
| **一次性任务**（`ty:1`） | 手动运行 | 需开启悬浮助手 |

### 3. 预置任务（`.xtsks`）

`app/src/main/assets/presets.xtsks` 内置 5 个币安事件合约示例任务（属于模板包，不是平台默认首页）：

| 任务 | 类型 | 用途 |
|---|---|---|
| `BN-导出控件树(手动)` | 一次性 | 导出当前界面无障碍树，用于校准选择器 |
| `BN-页面临测(手动)` | 一次性 | 校验当前是否在事件合约页 |
| `BN-导航到事件合约(手动)` | 一次性 | 从首页导航到事件合约页 |
| `BN-UP信号下单(5U)` | 常驻 | 收到 `UP` 信号 → 填金额 → 点「上涨」 |
| `BN-DOWN信号下单(5U)` | 常驻 | 收到 `DOWN` 信号 → 填金额 → 点「下跌」 |

> 这 5 个任务由 `tools/build_presets.js` 生成，**不要手改 `.xtsks`**——checksum 会失效。改脚本后重新生成。

---

## 架构：平台分层与 SignalHub 子系统

平台本体是任务定义、触发、执行与复用；SignalHub 只是可选的事件入口，事件合约是其中一个高风险模板包。

| 层 | 职责 |
|---|---|
| Platform Shell | 工作台 / 任务 / 模板 / 工具；14 routes；亮暗主题 |
| Task Domain | 任务定义、分组、触发、编辑、快照、导入导出 |
| Engine | `tasker-engine`：applet 树、运行时、序列化 |
| Execution | A11y / Shizuku / UiAutomator 执行后端 |
| Signal & Events | SignalHub HTTP 入口 → 风控 → dispatch（可选） |
| Storage & Portability | `.xtsk/.xtsks`、SAF、模板包、快照 |
| Diagnostics & Config | AppConfig / AppLogger / AppError / 审计 |

### SignalHub 子系统

```
┌──────────────────────────────────────────────────────────────┐
│                        外部信号源                             │
│              (交易策略 / 行情监控 / 任意 HTTP 客户端)          │
└───────────────────────────┬──────────────────────────────────┘
                            │ POST /signal  {"group","signal","signal_id","params"}
                            ▼
┌──────────────────────────────────────────────────────────────┐
│  SignalHub (task/signal)  ——  HTTP 服务 + 消费式 /poll 队列   │
│    · token 鉴权    · 限流 60s/30 次    · signal_id 幂等去重    │
└───────────────────────────┬──────────────────────────────────┘
                            │ dispatch(tasks, events)
                            ▼
┌──────────────────────────────────────────────────────────────┐
│  ResidentTaskScheduler  ——  全系统唯一任务执行入口            │
│    · 类型校验    · 忙碌/overheat 判定    · 返回 DispatchResult │
└───────────────────────────┬──────────────────────────────────┘
                            │ admit(group, signal, task, events)
                            ▼
┌──────────────────────────────────────────────────────────────┐
│  risk/SignalHub  ——  分组风控闸门                             │
│    ALLOW           → 立即执行                                │
│    DENY            → 冷却中 / 超预算 → 429                    │
│    QUEUED_CONFIRM  → 通知栏二次确认 → 用户点按后执行          │
└───────────────────────────┬──────────────────────────────────┘
                            │ task.launch(runtime)
                            ▼
┌──────────────────────────────────────────────────────────────┐
│  tasker-engine  ——  applet 树解释器                          │
│    rootFlow → preloadFlow → when(signalReceived) → do[...]   │
└───────────────────────────┬──────────────────────────────────┘
                            │ click / setText / ...
                            ▼
┌──────────────────────────────────────────────────────────────┐
│  AutomatorService  ——  辅助功能 或 Shizuku 执行器             │
└──────────────────────────────────────────────────────────────┘
```

### 模块依赖

```
app  ──┬── tasker-engine          引擎：applet 树、运行时、序列化、CRC32
       ├── coroutine-ui-automator 协程化 UI 操作封装
       ├── ui-automator           UiAutomator 移植（无障碍 + Shell 双后端）
       ├── shared-library         日志、trace、通用 ktx
       ├── hidden-apis            隐藏 API 桥（compileOnly）
       └── assists*               截图 / OpenCV / 多进程辅助
```

---

## 事件合约模板包：SignalHub 高风险示例

> 这不是平台主流程；只是用 SignalHub + 模板包 + 风控闸门演示一个高风险场景。平台核心仍是任务定义 → 触发 → 执行 → 复用。

以 `BN-UP信号下单(5U)` 为例，任务结构：

```
rootFlow
├── preloadFlow           注册「当前窗口」referent
├── when  [signalReceived == "UP"]      未命中 → 整个任务结束
└── do
    ├── if [containsUiObject 文本=="事件合约"]
    ├── then
    │   ├── containsUiObject [isEditable]        → 金额输入框
    │   ├── setText "5"
    │   ├── suspension 600ms
    │   ├── containsUiObject [文本=="上涨" && isClickable]  → 上涨按钮
    │   ├── click
    │   └── toast / logcat
    └── else
        └── toast "不在事件合约页，已忽略"
```

**为什么要 `文本=="上涨" && isClickable` 双条件**：币安资源表里「上涨」出现 2 次——`events_trade_trade_direction_higher`（下单按钮）与 `events_payout_ratio_h`（表格列头）。只按文本匹配可能点到列头。

### 外部信号源示例

```bash
# 触发一次做多
curl -X POST http://<手机IP>:8765/signal \
  -H "X-Token: <你在设置里配置的令牌>" \
  -H "Content-Type: application/json" \
  -d '{"group":"binance","signal":"UP","signal_id":"order-20261108-001","params":{"amount":5}}'
```

响应：

```json
{"ok":true,"dispatched":1,"status":"executing","queued":0,"denied":0,"dropped_busy":0}
```

`status` 取值：

| 值 | 含义 |
|---|---|
| `executing` | 已启动执行 |
| `pending_confirm` | 已进入待确认队列，等待用户点按通知 |
| `denied` | 被冷却窗口 / 每小时预算拒绝 |
| `dropped_busy` | 目标任务正在执行且无 `waitFor` 可注入，信号被丢弃 |
| `no_task` | 没有任何任务订阅该信号 |

---

## HTTP 接口

服务默认端口 `8765`，在「更多 → 平台设置」中配置端口与令牌。

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| `POST` | `/signal` | `X-Token` | 投递信号。请求体见上 |
| `GET` | `/poll?group=&timeout=` | `X-Token` | **消费式**拉取信号，取出即删；无积压则挂起至多 `timeout` 秒（默认 10，上限 60） |
| `GET` | `/healthz` | 可选 | 匿名返回 `{"ok":true}`；带 `X-Token` 时额外返回分组列表 |

**安全默认**：令牌未配置时，`/signal` 与 `/poll` **拒绝一切请求**。

**幂等**：`POST /signal` 携带 `signal_id` 时，同一 id 在 10 分钟窗口内只受理一次，重复请求返回 `{"ok":true,"duplicate":true}`。

---

## 构建

### 环境要求

| 项 | 版本 |
|---|---|
| JDK | 17 |
| Android SDK | API 36 |
| Gradle | 8.13（随 wrapper 提供） |

### 步骤

```bash
git clone <repo-url>
cd autotask
./gradlew :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

### 平台 UI 预览（G0）

平台新壳默认关闭，`ui_platform_v2=false` 时启动仍是旧 5 tab。预览方式：

1. 打开旧壳“更多 → 版本信息”，**长按版本信息行**，会切换 `ui_platform_v2` 并重启到 4 tab 新壳。
2. 新壳“工具”页提供“切换回旧版 UI”，写回 `ui_platform_v2=false`。
3. `.xtsk/.xtsks` 外部导入仍由旧壳处理；G0 新壳不吞导入 Intent。

当前新壳只是 G0 空壳，工作台/任务/模板/工具的真实内容在 G1/G2 接入。

> **无需 `local.properties`**。若没有该文件，构建会使用 Android Studio 生成的 debug 签名。仅在需要自定义签名时创建：

```properties
# local.properties
sdk.dir=/path/to/Android/SDK
storeFile=my-release.jks
storePassword=****
keyAlias=****
keyPassword=****
```

### 测试

```bash
./gradlew :app:testDebugUnitTest    # JVM 单测
./gradlew :tasker-engine:test
```

---

## 目录结构

```
autotask/
├── app/                         主应用（UI + 服务 + 业务层）
│   ├── src/main/
│   │   ├── java/top/xjunz/tasker/
│   │   │   ├── task/
│   │   │   │   ├── applet/      applet 实现与注册表
│   │   │   │   │   ├── action/  动作（含 DumpUiTree 控件树导出）
│   │   │   │   │   ├── criterion/ 条件（含信号条件）
│   │   │   │   │   └── option/registry/  21 个注册表
│   │   │   │   ├── runtime/     调度器（Resident / Oneshot）
│   │   │   │   ├── signal/      SignalHub + SignalCore（纯逻辑，可单测）
│   │   │   │   ├── risk/        分组风控闸门
│   │   │   │   ├── llm/         LLM 决策 + 安全策略
│   │   │   │   └── storage/     任务持久化
│   │   │   ├── service/         无障碍 / Shizuku 执行器
│   │   │   ├── ui/              界面
│   │   │   └── autostart/       开机自启
│   │   ├── assets/presets.xtsks 预置任务（由 tools/ 生成）
│   │   └── res/
│   ├── src/test/                JVM 单测
│   └── screenshots/
├── tasker-engine/               applet 树引擎（Android library；核心可在 JVM 跑测试）
├── coroutine-ui-automator/      协程化 UI 操作
├── ui-automator/                UiAutomator 移植
├── shared-library/              日志 / trace / ktx
├── hidden-apis/                 隐藏 API 桥
├── assists*/                    截图 / OpenCV / 多进程辅助
├── design/final/                唯一原型、UI_SPEC、token、Android starter、预览
├── tools/                       预置任务生成、门禁与看板校验（Node.js）
│   ├── xtsk.js                  .xtsks 读写 + CRC32 独立实现
│   ├── build_presets.js         生成 presets.xtsks
│   ├── check_presets.js         结构不变量门禁
│   └── validate-dashboard.js    看板与 CSV 一致性门禁
├── workflow/                    两张活跃任务图：repo-consolidation + ui-1to1-closeout
├── AGENTS.md                    唯一 AI 操作契约
└── docs/
    ├── 00-canon/                唯一事实源：蓝图/真值/台账/进度
    ├── audit/                   当前审计与证据
    ├── archive/                 历史索引，只读
    ├── exports/                 当前生成物快照，只读
    └── board-data/              唯一 canonical 看板数据（surfaces/contract/governance/chain/pulse）
```

看板唯一 active 入口：`prototype/board/PROJECT-BASELINE.html`
（生成 `prototype/board/tools/generate_baseline.py`，刷新 `refresh_board.py`，门禁 `board_gate.py`；
旧 `docs/board/` 与 `docs/PROJECT_STATUS.html` 已归档到 `docs/archive/board-20261208/`）。

---

## 测试与门禁

### 单元测试

当前实测 **122 个唯一 JVM 用例**（app 108 + engine 14），0 失败、0 跳过。下表是信号链路的 45 个纯逻辑用例：

`app/src/test/kotlin/top/xjunz/tasker/task/signal/` — 45 个用例，覆盖信号链路全部纯逻辑与 HTTP 契约：

| 测试类 | 用例 | 覆盖 |
|---|---:|---|
| `PendingSignalQueueTest` | 6 | 消费式读取 / FIFO / 分组隔离 / 超容量丢最旧 / 空队列 |
| `IdempotencyCacheTest` | 5 | 首见放行 / 重复拦截 / 独立 id / TTL 过期 / 容量有界 |
| `SignalHttpTest` | 4 | 鉴权 / 方法 / 路径 / 健康检查 |
| `GroupSignalGateTest` | 3 | 冷却 / 预算 / 确认队列 |
| `SignalMetricsTest` | 1 | 计数快照 |
| `SignalPayloadTest` | 6 | signal 名 / params 后接字段 / 嵌套 / 无 params / 非法 JSON / 非对象 params |
| `SignalEventNamesTest` | 3 | 全部 24 类事件均有名 / 24 号映射 / 未知类型占位 |
| `SignalRequestContractTest` | 8 | 请求字段、必填、类型、错误码 |
| `SignalResponseContractTest` | 9 | 200/400/401/429/503、错误体、healthz/poll |

### 预置任务门禁

```bash
node tools/check_presets.js app/src/main/assets/presets.xtsks
```

7 项不变量，退出码非 0 即失败：

| # | 检查 |
|---|---|
| A | checksum 与内容自洽 |
| B | 根 flow 首位是 `preloadFlow` 且声明「当前窗口」referent |
| C | 每个 `containsUiObject` 都带 `rfc[0]` 且指向已声明的 referent |
| D | 每个 `elseFlow` 的 relation 是 `REL_OR` |
| E | `thenFlow` / `doFlow` 的 relation 不是 `REL_ANYWAY` |
| F | `click` 引用的 referent 必须被声明 |
| G | `do` / `then` 必须有 `If` / `When` 前驱 |

> G 项对应一个真实踩过的坑：`Do.shouldBeSkipped` 要求 `ifSuccessful == true`，该值只由 `If`/`When` 置位。缺少前驱时整个 `do` 会被**静默跳过，而运行记录仍显示「成功」**。

---

## 已知限制

| 限制 | 说明 |
|---|---|
| **业务锚点未在真机校准** | 预置的币安任务选择器基于资源表静态逆向，尚未在真实币安 App 上验证 |
| **自定义数字键盘** | 币安金额输入使用 `id/kitNumKeyboard`，`ACTION_SET_TEXT` 是否生效待真机确认 |
| **单一 `UiAutomation`** | 与其他基于 `UiAutomation` 的工具互斥 |
| **仅 release 为 arm64-v8a** | `abiFilters` 限定；debug 已含 arm64-v8a + x86_64，x86 模拟器可装 debug |
| **信号服务为明文 HTTP** | 未启用 TLS，应仅在可信内网使用 |
| **`/signal` 幂等依赖 `signal_id`** | 不传 `signal_id` 则不去重；无请求签名/重放时间窗 |
| **运行记录与日志只在本机** | `files/runs/runs.jsonl`、`files/logs/autotask-*.log`，默认保留 7 天/最多 2000 条；不上传，诊断包需手动从 Tools 导出 |
| **诊断包已脱敏但不是匿名** | 含设备型号/版本/任务标题；分享前仍需人工检查 |
| **备份/明文 HTTP 待收口** | `allowBackup=true`、`usesCleartextTraffic=true` 仍保留，决策与风险见 `docs/audit/2026-12-04-security-decisions.md` |

校准方法：在真机上打开目标页面，运行「BN-导出控件树」，取回 `Android/data/top.xjunz.tasker/files/probe/ui-tree.txt`，据此修正选择器。

---

## 贡献

1. Fork 并创建分支
2. 改动预置任务请改 `tools/build_presets.js` 后重新生成，并跑门禁
3. 提交前确保 `./gradlew :app:assembleDebug` 与 `./gradlew :app:testDebugUnitTest` 均通过

---

## License

[Apache-2.0](LICENSE)

本项目基于 [xjunz/AutoTask](https://github.com/xjunz/AutoTask) 二次开发。

> **免责声明**：本项目仅供学习与技术研究。使用者须自行承担一切后果，包括但不限于因自动化操作导致的账户风险、资金损失或违反第三方服务条款。
