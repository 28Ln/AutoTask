# 11 段全链路证据（AT-UI-024 / 交付）

| 段 | 等级 | 证据 |
|---|---|---|
| 定义/编辑 | E3 | editor-dark.png（真实 183 applet 流程）+ editor 保存路径（G2 历史 E3 11-29 05:27:58） |
| 导入/导出 | E2 | TaskImporter 测试 + 工具页导入导出入口（历史 E3 9->13） |
| 触发（定时/信号/界面） | E2 | SignalCore/Criterion 测试；信号只入队 |
| 调度/风控 | E2 | ResidentTaskScheduler 单Terminal路径；InboxConfirm 逐条（7 用例） |
| 执行（A11y） | ENV-BLOCKED | A11Y 无法经 adb 授予；需真机 |
| 人工确认 | E2 | InboxConfirmController 确认/撤销/TTL 7 用例；E3 空态 |
| 日志/快照 | E3 | logs2000.png（2000·已显示1440）；RunLiveness 中断态 |
| 信号服务 | E2 | SignalHub 本地 socket 路径（D06/D13 待修，见 tech-debt） |
| LLM | E2 | LlmPage 测试连接入口；SafetyPolicy 单测待补 |
| 发布/回滚 | E3 | old-shell-fresh-install.png（默认 false -> 旧 5 tab）；FeatureFlags 测试 |
| 证据链 | E3 | docs/audit/evidence/*（theme 28/状态/横屏/性能/可靠性/a11y/链/设计） |

范围：7 段 E3/E2 已取证；A11y 执行段 ENV-BLOCKED（真机+无障碍授予）；安全 P1（D06/D13/D11）技术债仍在，见 tech-debt.md。
