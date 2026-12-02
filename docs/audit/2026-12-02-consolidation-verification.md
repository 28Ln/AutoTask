# 仓库收口验收记录（2026-12-02）

> 执行环境：`client:1044603:1070239665632601`（Windows，PowerShell 7.6.4）
> 设备：`emulator-5554`，390×844 override，160dpi
> 口径：命令输出 > 截图 > 文档；没有命令或截图的项不写“通过”。

## 1. 构建与测试

| 命令 | 结果 | 证据 |
|---|---|---|
| `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :tasker-engine:test` | PASS，3m40s | `build/consolidation/build-test.log`（本地生成物，不入库） |
| app JVM | 91 tests / 0 failures / 0 errors / 0 skipped | `app/build/test-results/testDebugUnitTest/*.xml` |
| tasker-engine debug | 14 tests / 0 failures / 0 errors / 0 skipped | `tasker-engine/build/test-results/testDebugUnitTest/*.xml` |
| tasker-engine release | 14 tests / 0 failures / 0 errors / 0 skipped | `tasker-engine/build/test-results/testReleaseUnitTest/*.xml` |
| APK（C4 历史时点） | 53,605,319 B | `app/build/outputs/apk/debug/app-debug.apk` |
| APK SHA256（C4 历史时点） | `045B7A496E57B79B5361F07F4B53F9A5326ECF7AA992B6ED07FC7CEBE17D5383` | `Get-FileHash`；x86_64 debug 解阻后包已变更，见 `PROGRESS.md` |

唯一用例口径：**105**（app 91 + engine 14）；engine debug/release 双跑不计入唯一数。

## 2. lint

| 命令 | 结果 |
|---|---|
| `.\gradlew.bat :app:lintDebug` | BUILD SUCCESSFUL，6m35s |
| `app/build/reports/lint-results-debug.txt` | **0 errors, 607 warnings** |

lint 通过不等于视觉/交互通过；607 warnings 仍是债务，不写成 100% 质量。

## 3. 仓库门禁

| 命令 | 结果 |
|---|---|
| `node tools/check_presets.js app/src/main/assets/presets.xtsks` | ALL INVARIANTS PASS（5 个 .xtsk） |
| `node tools/check_repo.js` | ALL CHECKS PASS |
| `node tools/check_repo_hygiene.js` | PASS，TRACKED: 1164 |
| `node tools/validate-dashboard.js` | PASS，12 metrics / 21 CSV rows / 14 page rows |
| `workflow/validate-workflow.ps1 -TasksFile workflow/repo-consolidation-tasks.json` | 13 tasks / 0 duplicate / 0 missing dep / 0 cycle |
| `workflow/validate-workflow.ps1 -TasksFile workflow/ui-1to1-closeout-tasks.json` | 22 tasks / 0 duplicate / 0 missing dep / 0 cycle |

## 4. 实机截图

| 页面 | 主题 | 视口 | 证据 |
|---|---|---|---|
| 模板包详情 | 暗色 | 390×844 | `docs/audit/evidence/consolidation/template-sheet-dark-390x844.png` |
| 模板包详情 | 亮色 | 390×844 | `docs/audit/evidence/consolidation/template-sheet-light-390x844.png` |

截图显示：底部 sheet、顶部 handle、24dp 顶圆角、accent 主按钮、outline 取消按钮；模板卡正文与导入 4 个任务按钮可见。

## 5. 未验证

- 无 arm64 真机：D01–D03 的币安选择器、数字键盘、真实下单 E2E 仍为 0 样本。
- 14 页 1:1：0/14 达到 10/10；模板 sheet 已修但未重算逐页总分。
- 编辑器树/拖拽、39 图标、8 动效、15 sheet 的其余 14 个、日志步骤展开、任务行动画仍未完成。
- 本轮未跑 androidTest；未跑完整 14 页横屏/长内容截图矩阵。

## 6. 分批交付

| 批次 | 提交 | 内容 |
|---|---|---|
| 1 | `fc15a6c` | 设计/工作流唯一化，移除旧变体、旧图、旧 Prompt、旧导出 |
| 2 | `484d075` | `PlatformSheet` + 模板包详情生产切片 |
| 3 | `48af897` | canon 同步、看板/CSV、验收记录、sheet 证据 |
| 4 | `24858c5` | C4 收口记录 |
| 5 | `593220e` | 修正加权交付度公式 |

- 远端：`ssh://ssh.github.com:443/28Ln/AutoTask.git`；五批已推送，`origin/main` = `593220e`。
- tag：`consolidation-2026-12-02`，指向 `593220e`。
- 在线看板：`https://icn55tlljywx.doubao.link/app/app_17k5y7ak0y2`。

## 7. 结论

- **仓库收口 C0/C1/C2/C3/C4：PASS。**
- **产品 1:1：未通过。** 页面 1:1 平均 51%，0/14 达标；不能把仓库干净写成产品完成。
- **加权交付度：69%** = 30% 原型完整度 90 + 35% 实际实现度 70 + 35% 1:1 50；不是 Gate 通过率，也不是 1:1 达标率。机器快照见 `docs/exports/AutoTask-progress-2026-12-02.csv`。
