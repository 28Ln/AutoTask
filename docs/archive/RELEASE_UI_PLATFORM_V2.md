# UI 平台化 v2 · 灰度 / 监控 / 回滚（AT-UI-029）

> 一页回滚文档。开关即回滚：`ui_platform_v2` 关闭 → 旧 5 tab 壳原样，不删代码/资源。

## 1. 开关优先级

`ui/platform/FeatureFlags.kt`：

1. `FeatureFlags.override`（远程/本地强制，灰度脚本或远端下发；null=未设）
2. `Preferences.uiPlatformV2`（用户本地：关于页/设置页可切）
3. `AppConfig.Platform.UI_PLATFORM_V2_DEFAULT`（编译默认，当前 `false`）

生效值即 `FeatureFlags.platformV2Enabled`；`EntryRouterActivity` 据此选 `PlatformMainActivity`（新）或 `MainActivity`（旧）。

## 2. 灰度策略

- **阶段 A（默认态）**：`UI_PLATFORM_V2_DEFAULT=false`，全量走旧 5 tab；新壳只对内部账号用本地开关试跑。
- **阶段 B（内部）**：`FeatureFlags.override=true` 写入内部灰度包；收集监控指标。
- **阶段 C（部分放量）**：按远端下发 override 的账号白名单放量；指标达标再扩。
- **阶段 D（全量）**：默认改 `true`；旧 5 tab 代码保留 1 个 release 作为回滚兜底。
- **撤回**：任阶段把 override 置 `false`（或删）→ 下一冷启动回旧壳，无需发版。

## 3. 监控指标（`PlatformMetrics`，进程内计数）

| 指标 | 计数字段 | 阈值/动作 |
|---|---|---|
| 崩溃率 | `crashCount` | > 0.5% 会话 → 停止放量 |
| 任务误触 | `misTapCount` | > 3/1000 次操作 → 排查选择器 |
| 收件箱确认错误 | `confirmErrorCount` | > 0 → 回退确认 UI |
| 页面启动耗时 | `pageLaunchMs(route)` | 冷启 > 1s → 查骨架/加载 |

读取：`PlatformMetrics.snapshot()`；production 由发版侧接远端上报（当前仅进程内，重启归零）。

## 4. 回滚步骤（≤ 3 步）

1. 将 `FeatureFlags.override = false`（远端或本地）。
2. 冷启动 App → `EntryRouterActivity` 进旧 `MainActivity`（5 tab 原样）。
3. 无需卸载、无需变 APK；若包体本身要回退，用 `device-cycle.ps1 -Apk <旧包>` 或 `git revert`。

验证：`adb logcat | grep EntryRouter` 无异常；旧壳 5 tab（已启用/常驻/单次/智能中心/更多）可达。

## 5. 发布说明要点

- **IA 变更**：新壳 4 一级入口（工作台/任务/模板/工具）+ 10 子页；事件合约降为模板第 3 包（高风险）。
- **权限变化**：无新增敏感权限；通知/无障碍/电池/Shizuku 沿用旧壳，新壳显式列「用途/拒绝影响/操作」。
- **数据不变声明**：`.xtsk` 格式不变；迁移只发生在 v<16 老文件（`.pv16` 标记），任务文件与本地数据不删除；回滚后旧壳读同一份数据。
- **已知限制**：见 `docs/RELEASE.md` §5（真机 E3、正式签名、推送权限）。