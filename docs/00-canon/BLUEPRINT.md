# AutoTask Blueprint

> 目标形态：**平台级自动化应用**，不是交易信号终端。
> 一句话：用户把“任务”定义一次，平台负责触发、执行、复用；事件合约只是其中一个高风险场景包。

## 1. 产品定位

AutoTask 更接近 **Tasker / AutoJS 类平台**：

- 核心对象是 **任务（XTask）**：触发条件 + applet 流程 + 运行策略。
- 核心动作是 **定义 → 触发 → 执行 → 复用**。
- 核心资产是 **模板包 / 导入导出 / 分享 / 快照 / 运行记录**。
- 事件合约、微信自动化、日常效率只是模板包；不得占据首页主叙事。
- 交易场景是“高风险模板包”，不是平台本体。

## 2. 架构分层

```text
┌──────────────────────────────────────────────┐
│ 1. Platform Shell                            │
│    工作台 / 任务 / 模板 / 工具；14 routes     │
│    Material3 Views；亮暗主题；长列表/长期运行 │
├──────────────────────────────────────────────┤
│ 2. Task Domain                               │
│    任务定义、分组、触发、编辑、快照、导入导出 │
├──────────────────────────────────────────────┤
│ 3. Engine                                    │
│    tasker-engine：applet 树、运行时、序列化  │
├──────────────────────────────────────────────┤
│ 4. Execution                                 │
│    A11y / Shizuku / UiAutomator 双后端        │
├──────────────────────────────────────────────┤
│ 5. Signal & Events（可选）                   │
│    SignalIngress（HTTP）→ RiskGate → dispatch│
│    事件合约只是该层的一个使用场景             │
├──────────────────────────────────────────────┤
│ 6. Storage & Portability                     │
│    .xtsk/.xtsks、SAF、模板包、快照            │
├──────────────────────────────────────────────┤
│ 7. Diagnostics & Config                      │
│    AppConfig / AppLogger / AppError / 审计     │
└──────────────────────────────────────────────┘
```

## 3. 模块与目录目标

### 3.1 保留的 Gradle 模块

物理目录暂不整体搬家；先冻结边界，再按 H3 小步迁移。

| 逻辑组 | 现有模块 | 职责 |
|---|---|---|
| platform | `app` | Android 壳、UI、平台服务编排 |
| engine | `tasker-engine` | 任务引擎；当前是 Android library（允许 Android framework，不允许 app UI/Service 依赖） |
| automation | `ui-automator`、`coroutine-ui-automator`、`hidden-apis` | UI 操作、协程封装、隐藏 API |
| assists | `assists`、`assists-log`、`assists-mp`、`assists-opcv` | 截图、日志、多进程、OpenCV |
| shared | `shared-library` | trace、通用 ktx、异常工具 |
| tools | `tools` | 构建/校验/导入导出脚本 |

### 3.2 目标目录

```text
docs/00-canon/          唯一事实源
docs/archive/           历史材料，只读
docs/exports/           生成物，只读
workflow/               活跃任务图
design/                 UI 设计基准与 Android starter
tools/                  可复现脚本
app/                    Android 平台壳
tasker-engine/          引擎
shared-library/         共享基础
...                     assists / automation 模块
```

### 3.3 收敛规则

- `app/src/main/java/top/xjunz/tasker/` 内新增 `core/`，只放 **config / logging / error** 三类基础设施；不把业务塞进 core。
- 旧 `ui/` 保留为 legacy；新平台壳进 `ui/platform/`，通过 `EntryRouterActivity` 切换。
- `tasker-engine` 允许 Android framework 依赖；禁止新增 `app` 的 Activity/Service/UI 依赖。当前已有的 `appcompat` 与 `:ui-automator` 依赖登记为待收敛项，不在 H0–H3 强行移除。
- 脚本只放 `tools/`；一次性临时文件放 `build/` 或 `tmp/`，不提交。
- 所有活跃 workflow 只放 `workflow/`；design 包内只保留设计说明，不复制任务图。

## 4. 平台信息架构

一级入口固定 4 个：

1. **工作台**：正在跑、待确认、最近运行、平台检查。
2. **任务**：分组、搜索、详情、流程编辑器。
3. **模板**：日常效率 / 微信自动化 / 事件合约（事件合约排第 3，高风险标识）。
4. **工具**：自动化服务、调试工具、平台服务、设计规范。

子页 10 个：`detail / editor / inbox / logs / run / settings / permissions / signal / llm / system`。

规则：

- 事件合约不得出现在首页 hero 或默认首屏。
- 高风险确认 **逐条**，不提供全选；5 秒撤销；TTL 可见。
- 任务库 >200 条用分页；日志 2,000 条边界；长期运行必须显示 A11Y / ENGINE / QUEUE / UPTIME。
- 亮/暗主题、密度、动效、系统主题全部可切。

## 5. 配置与基础设施目标

### AppConfig

- 所有端点、端口、默认模型、超时、限流、队列上限、日志保留期集中定义。
- BuildConfig / local.properties 只提供环境覆盖；业务代码不直接写 `127.0.0.1:11434`、`8765` 等魔法值。
- 运行时可改的值仍走 `Preferences`，但默认值来自 `AppConfig`。

### AppLogger

- 统一 tag、级别、trace id、任务 id、signal id。
- 旧 `logcat` 保留兼容；新代码必须走 `AppLogger`。
- 日志必须能回答：哪个任务、哪次运行、哪条信号、失败在哪一步。

### AppError

- 统一 `domain / code / userMessage / recoverable / cause`。
- UI 只展示用户能行动的文案；技术细节进日志/审计。
- 不允许 `catch (Throwable) {}` 空吞；至少记录并归类。

## 6. AI 开发模型

- 项目全交 AI：任务必须是 **原子、可验证、可回滚** 的。
- 不做工时估算；用 `Gate`、`READY`、`evidence`、`stop-the-line`。
- 一个任务一个写入者；共享文件由 Foundation 独占。
- 先更新 `PROGRESS`，再写代码；Gate 通过后更新 `TRUTH`；债务变化更新 `LEDGER`。
- 任何“看起来顺手”的跨模块改动，拆成新任务。

## 7. 非目标

- 不在 H0–H3 做 UI 重构；UI 是 H4 Gate 之后的独立 Workflow。
- 不做全量 Compose 迁移；沿用 Material3 Views。
- 不在 UI 任务里改任务引擎、`.xtsk` 格式、交易风控。
- 不把历史审计分数当当前真值；历史分只作基线。
- 不接真实资金，直到 E3 真机端到端证据存在。

## 8. 产品闭环与三份契约（2026-12-01 复盘补充）

> 本节修正“以页面为中心”的读法：页面只是控制台，核心资产是**任务包 + 运行时契约**。当前 4 tab 实现保留；目标信息架构在 D20 收敛，不在本节直接改代码。

### 8.1 完整闭环

```text
设备能力预检
  → 模板发现 / 导入
  → 任务定义 / 编辑
  → 校验 / 打包（.xtsk / .xtsks）
  → 启用 / 订阅触发
  → 事件进入（系统事件 / 时间 / HTTP / LLM）
  → 准入（鉴权 / 幂等 / 限流 / 风控）
  → 排队 / 逐条人工确认
  → 调度 → 引擎 → A11y / Shizuku 执行
  → 运行记录 / 快照 / 指标 / 恢复
  → 复用 / 分享 / 版本化 → 回到任务包
```

### 8.2 三份必须补齐的契约

| 契约 | 必须回答 | 当前状态 |
|---|---|---|
| **任务包契约** | 这个包是什么、依赖哪个 App/系统能力、需要什么权限、参数是什么、风险级别、来源是否可信 | `.xtsk/.xtsks` 可导入，只有 checksum 与冲突策略；缺 manifest、版本、兼容声明、参数 schema、签名 |
| **执行契约** | 触发一次到底执行几次、失败是否重试、忙时丢弃还是排队、确认多久过期、重启是否恢复 | 代码有 busy/overheat、幂等、确认 TTL、待确认恢复；未形成用户可理解的统一语义 |
| **证据契约** | 哪个任务、哪次触发、哪条信号、哪一步失败、用了哪个选择器、能否回放 | 有运行记录、步骤快照、日志、metrics；尚未统一 runId/traceId/taskId/signalId 到任务包 |

### 8.3 目标信息架构

- **Build**：任务、模板、编辑器、任务包校验与版本。
- **Run**：工作台、收件箱、日志、运行详情、恢复。
- **Platform**：权限、自启动、SignalHub、LLM、设置、设计规范。
- 当前 4 tab（工作台 / 任务 / 模板 / 工具）是过渡实现；“工具”承担了 Run + Platform 的混合职责，由 D20 负责收敛。
- 事件合约仍是高风险模板包，不得成为首页主叙事，也不得作为平台唯一端到端证明；至少再补一条非交易 E2E。

### 8.4 判断标准

- 不以页面数量衡量完成度；以**任务包能否安全导入、执行、观测、恢复、复用**衡量。
- 不以单次演示衡量可用性；以**跨设备、跨 App 版本、重启后**的行为一致性衡量。
- LLM 只做任务生成/异常恢复建议，主执行路径必须是确定性 applet。
