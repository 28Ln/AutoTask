# DEMO — AutoTask 10 分钟演示脚本

> 目标：照着走完，不临场改代码。演示「定义 → 触发 → 执行 → 复用」。
> 前置：`ui_platform_v2=true`（新 4 tab 壳）；设备已装 debug APK；A11Y 权限按需授予。
> 每步后可用 `adb shell am force-stop top.xjunz.tasker` 复位应用。证据截图存 `docs/audit/evidence/demo/`。

## 0. 准备（1 分钟）

```powershell
# 装最新 debug 包并冷启动
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am force-stop top.xjunz.tasker
adb shell monkey -p top.xjunz.tasker 1
# 确认落在工作台、无 FATAL
adb logcat -d | Select-String 'FATAL EXCEPTION|ANR in top.xjunz.tasker'
```

## 1. 冷启动 → 工作台（1 分钟）

1. 冷启动落 **工作台**：顶部 Live Bar 显示 A11Y / ENGINE / SIGNAL / QUEUE 四段。
2. 四指标：任务数 / 运行中 / 待确认 / 今日运行。
3. 「正在执行」区块 + 「快速开始」+ 「收件箱」+ 「最近运行」+ 「平台检查」。
4. 点 Live Bar `A11Y` → 权限页；返回回平台壳。

- 证据：`home` 首屏截图；Live Bar 四段可点。

## 2. 任务库 → 详情 → 建任务（2 分钟）

1. 切 **任务** tab：真实任务列表（分组/搜索/筛选计数/行状态）。
2. 点任一任务 → **详情**（状态卡 / 元数据 / 触发方式 / 执行流程 / 底部运行·编辑·分享·启停）。
3. 点「编辑」→ **流程编辑器**：改一个节点值（如探针 `BN_PROBE_OK` → `BN_PROBE_OKX`）→ 保存 → 回详情，更新时间变化。

- 证据：清单/详情/编辑器/保存往返截图。

## 3. 运行一次（2 分钟）

1. 详情点「运行」→ 进入 `ServiceStarterDialog` 或任务助手；确认运行。
2. 回 **工作台**：正在执行区块出现该运行，QUEUE 更新。
3. 切 **日志**：按任务/状态筛选，看到本次运行行；点行 → **运行详情**（结果卡 + 步时间线 + Trace ID）。

- 证据：运行中计时、日志行、运行详情截图。

## 4. 收件箱确认 + 5 秒撤销（1.5 分钟）

1. 工具/工作台进 **收件箱**：HIGH RISK / SENSITIVE 分组，逐条 checkbox（**无全选**）。
2. 勾一条 → 确认 → **5 秒撤销窗口**出现；点撤销 → 不执行。
3. TTL 可见；金额旁标注「不是模拟金额」。

- 证据：收件箱分组、撤销窗口截图。

## 5. 模板导入（1 分钟）

1. 切 **模板** tab：PK-01/02/03，事件合约红色高风险标识排第 3。
2. 打开 PK-01 详情 → IMPORT；若冲突选「保留两者」。
3. 回工作台：任务数增加。

- 证据：模板页、导入结果截图。

## 6. 设置与主题（1.5 分钟）

1. 工具 → **设置**：主题三态（亮/暗/系统）、密度（标准/紧凑）、动效开关即时生效（同一 Activity 不重建）。
2. 数据与记录：SAF 导入/导出 `.xtsks`；日志/快照保留期。
3. 「关于」与「切换回旧版 UI」回滚入口。

- 证据：亮/暗设置页截图；切换后 ActivityRecord 不变。

## 7. 收尾（0.5 分钟）

- 切 `ui_platform_v2=false` → 冷启动回旧 5 tab，功能可用（回滚演示）。
- 展示 `prototype/board/PROJECT-BASELINE.html`（唯一 active 看板）的任务图、Gate 与 1:1 得分；旧 `docs/PROJECT_STATUS.html` 已于 2026-12-09 归档到 `docs/archive/board-20261208/`，只作历史；旧 `scorecard.csv` / `cross-matrix.csv` 只作历史，不作当前结论。

## 失败兜底

- 无 A11Y：运行类步骤降级为「代码级/E2」，并说明真实下单需 arm64 真机（D01–D03）。
- 设备被抢占（`cn.ln28.eventcontract` 测试台）：先 `pm disable-user`，短窗口取证。
