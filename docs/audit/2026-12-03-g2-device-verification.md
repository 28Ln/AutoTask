# 2026-12-03 G2 设备验证（390 暗色）

> 结论：5 个生产页面在 390×844dp 暗色下可渲染并截图；1:1 仍 **0/14**，G2 不能关闭。
> 设备证据只覆盖空态/停止态，不覆盖任务详情、编辑器、运行详情、设置类子页，也不覆盖亮色、360、420、长列表。

## 1. 设备与包

| 项 | 值 |
|---|---|
| 设备 | `emulator-5554`，`sdk_gphone64_x86_64`，Android 16（SDK 36） |
| 画布 | 1170×2532 px，480 dpi，即 390×844 dp |
| 主题 | 暗色 |
| 版本 | `2.1.0-fusion`，versionCode 19 |
| APK | `app-debug.apk`，118,658,835 B，SHA256 `34459F7EB445E772205B57B99665B9A70F7CFFC9CF3EEEA5F219D5B4EF4DA8BD` |
| 代码 | `59d176f`（本轮提交；APK 在提交前构建，源码差异仅为 `InboxPage.kt` 换行归一化） |

## 2. 已取得的截图

目录：`docs/audit/evidence/1to1/g2-2026-12-03/390/`

| 页面 | 文件 | 实际状态 |
|---|---|---|
| 模板 | `02-templates-390.png` | 3 PACKS · 9 TASKS；3 个模板包；筛选 chips；IMPORT |
| 任务库 | `03-tasks-390.png` | 0 任务 · 0 分组；搜索、全部/常驻/一次性/异常 chips；空态“还没有任务” |
| 工具 | `04-tools-390.png` | 服务 STOPPED；UPTIME/QUEUE/TODAY；6 个工具入口 |
| 收件箱 | `05-inbox-390.png` | 队列为空；最近处理 CLOSED |
| 运行日志 | `06-logs-390.png` | 0 条；保留策略 7 天 / 2,000 条；全部/失败/常驻/一次性 chips |

补充基线：工作台暗色壳层沿用 `docs/audit/evidence/1to1/g1/platform-shell-reboot-390x844.png`。本轮工作台截图在启动闪屏阶段被覆盖，未把闪屏当工作台证据。

## 3. 未取得的部分

| 页面/状态 | 原因 |
|---|---|
| 详情 / 编辑器 / 运行详情 | 设备上没有可路由的任务与运行记录；未导入预置任务 |
| 设置 / 权限 / Signal / LLM / System | `PlatformSubpageActivity` 为 `exported=false`，shell 不能直接拉起；从 UI 进入时被第三方测试页抢占 |
| 工作台当前构建 | 启动后多次被第三方测试页覆盖；只保留 G1 基线，不冒充本轮截图 |
| 亮色 / 360 / 420 / 长列表 / 错误 / 权限拒绝 | 本轮未取得 |

## 4. 环境阻塞

模拟器数据分区带有 `cn.ln28.eventcontract.testpage`、`com.ln28.platformcore_server` 等测试应用。它们会在输入后自动切前台，并把 `top.xjunz.tasker` 置为 `enabled=3`（disabled-user），导致：

- `am start` 报 `Activity class does not exist`，实际是包被禁用；
- 截图落到 launcher、闪屏或 `FAKE PAGE - TEST DOUBLE`；
- 多次 `pm enable` 后仍会被重新禁用；
- 卸载测试应用会触发模拟器退出。

本轮通过 `pm enable --user 0 top.xjunz.tasker`、`am force-stop cn.ln28.eventcontract.testpage` 和快速连续截图，取得上述 5 页。没有把被抢占的截图计入证据。

## 5. 判定

- 生产页面证据：**5 页 × 1 态 = 5 个状态截图**；不是 5/14 达标，也不是 84/84。
- 1:1：**0/14**。缺少详情、编辑器、运行详情与全部边界态，不能评分到达标。
- G2：仍 `DOING`。008/010 可补“390 暗色首屏/模板总览”证据，但不满足各自完整验收。
- 下一步需要干净 AVD（无 ln28 测试应用）或真机；先导入 `presets.xtsks` 生成任务与运行，再按 14×6 状态逐页截图。
