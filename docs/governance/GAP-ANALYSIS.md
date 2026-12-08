# AutoTask 标准差距分析（Phase 1）

> ⚠️ **2026-12-03 历史判断，不是当前值；当前值见 [`docs/board/SOURCE-OF-TRUTH.md`](../board/SOURCE-OF-TRUTH.md)。**
> 本文件中的 **29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED** 是 2026-12-03 标准判定快照（54 项未按 2026-12-06/07 口径重算）；当前看板数字以 `docs/board/data/*.json` 为准。以下正文保留作为历史审计记录，不再作为当前状态引用。

> 标准：`AI 多项目统一工程治理标准 V1.0`
> 项目：`PRJ-AUTOTASK-001`
> 基线：`main` @ `0540203`，2026-12-03；当前快照：`2026-12-03`（R2 `d54d615`）
> 方法：当前对象 → 标准对象 → 当前状态 → 差距 → 改造动作 → 优先级。
> 状态只使用 `PASS / PARTIAL / FAIL / BLOCKED / NOT_APPLICABLE`，不用百分比代替结论。
> **当前快照**：`check_governance` 23/23 PASS（2026-12-06 live）；标准判定 **PARTIAL**（29 PASS / 22 PARTIAL / 2 FAIL / 1 BLOCKED）。交付指标见 `workflow/metrics.json`，不在本文件重复。

## 0. 总览

| 状态 | 数量 | 含义 |
|---|---:|---|
| PASS | 29 | 有实际证据，当前可用 |
| PARTIAL | 22 | 有基础，但有明确未完成项 |
| FAIL | 2 | 机制缺失或不可验证：视觉 diff、备份/恢复 |
| BLOCKED | 1 | 受外部条件限制：arm64 真机 + 币安账号 |
| NOT_APPLICABLE | 0 | 当前无确认不适用项 |

**结论：`PARTIAL`。** P0 身份/注册/唯一性、P0.5 文档漂移、P1-01–05 数据/接口/证据契约已落地；P1 的 runId/traceId 运行接入、P2 设计与素材深化、P3 自动化/视觉回归、P4 发布/备份仍开放。结构检查全过不等于治理完成。

## A. 项目治理

| # | 标准要求 | 当前状态 | 状态 | 差距 / 动作 | 优先级 |
|---|---|---|---|---|---|
| A1 | project_id 唯一 | `PRJ-AUTOTASK-001`，登记于 project-manifest | PASS | 保持稳定；改名不改 ID | P0 |
| A2 | 项目注册信息完整 | 名称/类型/版本/入口/root/git/canon 入口齐全 | PASS | 无 | P0 |
| A3 | 命名规范统一 | 项目/模块/Agent/页面/组件/API/素材/任务 ID 已分配 | PARTIAL | 旧文件名→新 ID 映射未全量登记 | P0 |
| A4 | 模块可查询 | 10 个 Gradle 模块登记，路径存在 | PASS | 依赖图仍是逻辑声明，不是 Gradle 解析图 | P1 |
| A5 | 项目入口有效 | `EntryRouterActivity.kt` 存在；默认旧壳、新壳需开关 | PASS | 入口有效，但“默认可交付面”未定 | P1 |
| A6 | 文档与实际架构一致 | canon 唯一；6 处漂移已收口；治理检查 no known drift | PASS | 保持每次改动后跑治理检查 | P0 |

## B. Agent 治理

| # | 标准要求 | 当前状态 | 状态 | 差距 / 动作 | 优先级 |
|---|---|---|---|---|---|
| B1 | agent_id 唯一 | 5 个角色：ORCH/FOUND/DESIGN/QA/REL | PASS | 无 | P0 |
| B2 | 职责清晰 | 每个角色有 responsibilities / not_responsible_for | PASS | 无 | P0 |
| B3 | 权限明确 | 每个角色有 read/write/forbidden | PASS | 权限是约定，不是运行时强制 | P1 |
| B4 | 调用协议明确 | AGENTS.md + task owner 字段 | PARTIAL | 无 request_id/task_id/caller/target 的机器调用记录 | P1 |
| B5 | 输入输出符合 Schema | input_schema/output_schema 是名称级 | PARTIAL | 未落 JSON Schema；无调用样例 | P1 |
| B6 | 调用日志可追踪 | `registry/invocation-log.jsonl` 3 条记录，request_id 唯一；`check_governance` PASS | PASS | 保持每次委派登记 | P1 |

## C. 数据治理

| # | 标准要求 | 当前状态 | 状态 | 差距 / 动作 | 优先级 |
|---|---|---|---|---|---|
| C1 | 数据契约明确 | `.xtsk/.xtsks` v2 schema + Blueprint §8.2 + SignalHub schema + API 内联 schema | PASS | 任务包结构、SignalHub 三接口契约均已建；后续只随字段变更维护 | P1 |
| C2 | 接口可验证 | `registry/api-registry.json` 记录 3 个 API；`SignalContractTest` 17 例 | PASS | 200/400/401/413/429/503、幂等重放、poll、healthz 已覆盖 | P1 |
| C3 | 版本可追踪 | API version 1.0.0；任务包 v2 `package_version` 已定义 | PARTIAL | v1 旧包无版本；App 读取 v2 清单未接 | P1 |
| C4 | 兼容性有记录 | `docs/governance/COMPATIBILITY.md`：v1/v2 × App 2.1.0-fusion、升级/回滚、签名边界 | PASS | 记录已建；v2 App 导入仍需测试 | P1 |

## D. 设计治理

| # | 标准要求 | 当前状态 | 状态 | 差距 / 动作 | 优先级 |
|---|---|---|---|---|---|
| D1 | 每个页面有唯一 ID | 14 个 `UI-AUTOTASK-*` | PASS | 无 | P0 |
| D2 | 正式原型源明确 | 唯一 HTML | PASS | 无 | P0 |
| D3 | 正式版本明确 | design v2.2.0，APPROVED | PASS | 与 app 2.1.0-fusion 分开记录 | P0 |
| D4 | 设计系统完整 | token 全；15 个组件已登记 props/styles/states | PARTIAL | 页面级 view holder 未全量登记 | P2 |
| D5 | 组件可查询 | 15 个共享组件 | PARTIAL | 只覆盖平台共享组件，不是全部 | P2 |
| D6 | 设计 Token 唯一 | `design/final/tokens.json` + 指针哈希 | PASS | 无第二份 token | P0 |
| D7 | 原型历史可追溯 | `design/final/DESIGN-CHANGELOG.md` 记录 v2.0–v2.2 | PASS | 每次设计源变更追加一条 | P1 |

## E. 素材治理

| # | 标准要求 | 当前状态 | 状态 | 差距 / 动作 | 优先级 |
|---|---|---|---|---|---|
| E1 | 素材有唯一 ID | 17 个 `AST-AUTOTASK-*` | PASS | 无 | P0 |
| E2 | 素材清单完整 | 96 个文件：原型/token/规范/starter/preview/icon | PARTIAL | 48 个 inline symbol 未逐项拆 ID | P2 |
| E3 | 文件路径有效 | 检查逐项存在 | PASS | 无 | P0 |
| E4 | 哈希可验证 | 单文件 + bundle SHA-256 | PASS | 无 | P0 |
| E5 | 图片完整 | 28 张预览；原型无位图 | PARTIAL | 无 14 页×6 态全量截图 | P3 |
| E6 | 字体完整 | 无 `@font-face`，系统字体 | PASS | 明确标记 not_applicable | P0 |
| E7 | 图标完整 | 39/39 使用点已映射；4 个底栏逐字节一致 | PASS | 48 个 inline symbol 中其余为装饰/重复，不再作为缺口 | P2 |
| E8 | 引用关系明确 | 页面 asset_ids 已登记 | PARTIAL | 组件级引用未全量 | P2 |
| E9 | 来源及许可已记录 | 项目内部；Material Symbols 许可未逐项核 | PARTIAL | 补图标来源/许可清单 | P2 |

## F. 前端实现

| # | 标准要求 | 当前状态 | 状态 | 差距 / 动作 | 优先级 |
|---|---|---|---|---|---|
| F1 | 原型与代码映射完整 | 14 页→42 个代码文件/测试 | PARTIAL | 组件级映射未全量；测试映射粗 | P2 |
| F2 | 页面结构一致 | 1:1 均值 51% | PARTIAL | 0/14 达 10/10 | P2 |
| F3 | 样式一致 | 平台页 0 处 Material 弹窗；旧壳残留 2 处；Motion 7 类有调用点 | PARTIAL | 旧壳回滚路径与剩余动效未收 | P1 |
| F4 | 素材一致 | 19 starter；14 一致、5 差异 | PARTIAL | 5 个差异需裁决 | P2 |
| F5 | 交互实现 | 状态/交互均值 51% | PARTIAL | 14 页交互不完整 | P2 |
| F6 | 响应式实现 | 原型 14/14 页可切 long；360/390/420 + 横屏 | PARTIAL | 生产侧逐页长内容/横屏截图不足 | P3 |
| F7 | 动态状态完整 | 原型 84/84 状态可切 | PARTIAL | 生产设备截图 5/84；代码覆盖 22/84；long 未逐页验收 | P3 |

## G. 视觉与功能验收

| # | 标准要求 | 当前状态 | 状态 | 差距 / 动作 | 优先级 |
|---|---|---|---|---|---|
| G1 | 原型版本正确 | v2.2.0 APPROVED | PASS | 无 | P0 |
| G2 | 程序截图已生成 | 28 张预览 + 5 张 G2 设备截图 | PARTIAL | 不是 84 态全量；详情/编辑器/设置类未取 | P3 |
| G3 | 视觉差异已检查 | 人工 1:1 审计 | FAIL | 无自动 diff/阈值/报告 | P3 |
| G4 | 功能测试通过 | JVM 122 唯一 0 失败；构建 PASS | PARTIAL | 真实 E2E 0；androidTest 未跑 | P3 |
| G5 | 响应式测试通过 | 部分截图 | PARTIAL | 未按 14×3 档逐页验收 | P3 |
| G6 | 未解决问题已登记 | LEDGER 34 closed / 8 active | PASS | 无 | P0 |
| G7 | 验收证据已归档 | docs/audit + evidence | PARTIAL | 缺 14 页 10/10 逐页证据 | P3 |

## H. 发布与持续维护

| # | 标准要求 | 当前状态 | 状态 | 差距 / 动作 | 优先级 |
|---|---|---|---|---|---|
| H1 | 代码版本明确 | `main` @ `879fef9`；tag `consolidation-2026-12-02` | PASS | 无 | P0 |
| H2 | 原型版本明确 | design v2.2.0 | PASS | 无 | P0 |
| H3 | 素材版本明确 | asset manifest 1.0.0 + hash | PASS | 无 | P0 |
| H4 | 设计变更可追踪 | `design/final/DESIGN-CHANGELOG.md` 已建 | PASS | 发版时同步设计版本 | P1 |
| H5 | 发布记录完整 | `RELEASE.md` 有记录；bundle 缺失；未绑定设计/素材版本 | PARTIAL | 增加 release manifest | P4 |
| H6 | 备份可恢复 | 无备份/恢复策略 | FAIL | 增加 backup/restore policy + 演练 | P4 |
| H7 | 全局治理版本明确 | 1.0.0 | PASS | 无 | P0 |

## I. 外部阻塞

| # | 事项 | 现状 | 状态 | 影响 |
|---|---|---|---|---|
| I1 | arm64 真机 + 币安测试账号 | 缺 | BLOCKED | D01/D02/D03、事件合约真机 E2E、真实下单不能验收 |

## 2. 最关键的 10 个差距

1. **真实执行链 0 样本**：触发→执行→失败/重启→运行记录没有一条真实 run；D01/D02/D03 仍被 arm64 真机 + 币安账号阻塞。
2. **1:1 0/14**：14 页均值 51.3%，editor 25%、home 45%、run 45%、inbox 48%；没有任何页达到 10/10。
3. **012 编辑器未收**：当前仍是摘要 + 旧 `FlowEditorDialog`，缺页内真实流程树、183 applet 搜索、节点编辑/删除/排序和保存写回。
4. **G2 状态证据只有 5/84**：390 暗色取得 templates / tasks / tools / inbox / logs 五页空态或停止态；详情、编辑器、运行详情、设置类子页未取。
5. **新壳默认关闭**：干净安装进旧 5 tab，新 4 tab 平台壳靠开关/深链；D20 仍开放。
6. **视觉回归缺失**：只有人工审计，没有自动截图 diff 和阈值；G3 仍 FAIL。
7. **发布未绑定设计/素材版本**：release 只记代码版本，不能复现对应界面；H5 PARTIAL。
8. **备份/恢复缺失**：设计源、token、素材清单没有恢复演练；H6 仍 FAIL。
9. **v2 清单读取与兼容未闭环**：`.xtsk/.xtsks` v2 结构、5 个预置任务 legacy + v2 自测、SignalHub 三接口契约已 PASS，App 读取 v2 清单未接。
10. **旧壳残留**：平台页已无 Material 弹窗，但旧 `PlatformPageFragment` 仍有 2 处，回滚路径未收。

## 3. 不可验证项

| 项 | 原因 | 处理 |
|---|---|---|
| 干净机器按 README 启动 | 未复验 | 列入 P1 验收 |
| 远端 CI 实跑 | 未取到运行记录 | 列入 P3 |
| 真实任务执行/证据链 | 0 run | 列入 P1/P3 |
| 事件合约真机链路 | 缺 arm64 + 账号 | BLOCKED，等用户提供 |
| 设计素材许可 | 未逐项核 | 列入 P2 |

## 4. 结论

- P0 身份/注册/唯一性：**已落地**，可以作为后续治理的底座。
- P1 数据契约/Agent 调用：**契约层已完成**；runId/traceId 运行接入仍待 P2/P3。
- P2 设计系统/素材/映射：**P2-01/P2-02 完成**；逐页生产截图、许可与映射粒度仍缺。
- P3 自动化/视觉回归：**未开始**，是 1:1 验收的前提。
- P4 发布/备份：**未开始**，是交货前的最后一道门。

下一步优先 012 页内编辑器、G2 状态证据（干净设备/真机），再排 P3 视觉回归与 P4 发布/备份；P3/P4 不抢跑。
