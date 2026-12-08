# G4 状态补课报告（home/tasks 缺失声明状态）

- 日期：2026-12-08（Asia/Shanghai）
- 执行：AutoTask SubAgent（只读测量 + 证据落盘；不改业务代码、不改分母、不 commit）
- 账本：`g4-state.json`（schema `autotask.g4-eval/v1`，由 `tools/ui-ir/g4_eval.py --evidence-root states --json` 生成，`accepted=false`）
- 机读清单：`state-manifest.json`（50 格逐格 MEASURED / NOT_MEASURED + 原因，生成器 `build_state_manifest.py`）
- 口径：`docs/governance/MEASUREMENT-RULES.md` §4（分母 = 契约全部锚点 × 全部声明状态 = 18 锚点 × 50 状态格 = **450**；未跑状态标 NOT_MEASURED 且计入分母；非裁剪轴 Δ≤2dp；滚动轴仅在完全可见且 offset 一致时比较，否则 CLIPPED 只排轴不排节点）

> 诚实声明：本轮**没有编造任何数值**。能在 HTML 原型与 Android debug 包两侧同 state+fixture 呈现的状态才计为测量；测不出来的一律 NOT MEASURED 并给原因。模拟器软件渲染、fixture 能力受限，导致 50 格中仅 5 格有同态运行时证据。

---

## 1. 结论摘要

| 指标 | 结果 |
|---|---|
| 声明状态总数 | 50（home 25 + tasks 25；各 5 screenState × 5 dataFixture） |
| 本轮有测量状态 | **5 / 50**（基线 3 个重新抓取 + 新增 error/0 两个） |
| 未测状态 | **45 / 50**（不可渲染 35、无运行时 10、设备不足 0、其他 0） |
| 总覆盖 | **19 / 450 = 0.042**（基线 16/450；新增 error 两态 +3 锚点格） |
| home 覆盖 | **5 / 250 = 0.020**，`g4_pass=false`（geometry_pass=false：home error 有 1 个非裁剪轴违规） |
| tasks 覆盖 | **14 / 200 = 0.070**，`g4_pass=false`（geometry_pass=true，但状态未跑全、覆盖远低于 0.95） |
| 全局 `g4_pass` | **false**；`accepted=false`（G4 远未通过，不得写成标准完成） |
| 相对基线缺口 | 2026-12-06 基线 3/50、16/450；缺失 **47 格**中本轮新补 **2 格**（home/tasks error/0-tasks），其余 **45 格** NOT MEASURED（分类见 §4）；基线 3 格本轮重新抓取并复现 16 锚点 |

两页 `g4_pass=false` 的直接原因（脚本 `fail_reasons`）：仅 2/25、3/25 个声明状态有测量；覆盖 0.020/0.070 远低于 0.95；home 存在非裁剪轴偏差 >2dp。**这不是“检查通过”，只是把可测的格子如实测了。**

---

## 2. 新测状态清单（5 个，均为本轮重新抓取的运行时证据）

每个状态目录 `states/<route>-<state>-<fixture>/` 内含：`<name>-android.xml`（uiautomator dump）、`<name>-android.json`（Android IR）、`<name>-html.json`（HTML IR）、`diff-<name>.json`、`<name>-android.png`、`<name>-html.png`。

| route | screenState / fixture | g4 状态 | 锚点 | 状态 pass | 非裁剪轴最大 Δ | CLIPPED 锚点 | diff |
|---|---|---|---|---|---|---|---|
| home | empty / 0-tasks | PARTIAL | 4/10 | **true** | 2.0（hero/metrics/empty 的 y=2，恰好 ≤2） | 无 | `states/home-empty-0-tasks/diff-home-empty-0-tasks.json` |
| home | error / 0-tasks | PARTIAL | 1/10 | **false** | 4.0（brand `w=-4` 违规） | 无 | `states/home-error-0-tasks/diff-home-error-0-tasks.json` |
| tasks | normal / 48-tasks | CLIPPED_ANCHOR | 6/8 | **true** | 1.0 | list、row（y/h 排除） | `states/tasks-normal-48-tasks/diff-tasks-normal-48-tasks.json` |
| tasks | empty / 0-tasks | PARTIAL | 6/8 | **true** | 1.0 | 无 | `states/tasks-empty-0-tasks/diff-tasks-empty-0-tasks.json` |
| tasks | error / 0-tasks | PARTIAL | 2/8 | **true** | 0.0 | 无 | `states/tasks-error-0-tasks/diff-tasks-error-0-tasks.json` |

> 说明：`PARTIAL` 表示该状态只测到部分契约锚点（其余锚点在该态被隐藏/一侧缺失，`bounds.comparable=false`），不是“整页通过”；状态级 pass 只代表已测几何。G4 页面通过另需全部 25 状态有测量且总覆盖 ≥0.95。

### 2.1 新增的两个 error/0-tasks 状态

- **home error/0-tasks**：Android 写 `files/ui_fixture.mode=error` 后，`DebugStateFixtures.apply` 抛异常（`DebugStateFixtures.kt:33`），Fragment 捕获后走 `renderError()`（`PlatformWorkbenchSection.kt:241`）；HTML 用 `?screen=home&state=error` 渲染通用错误层（`autotask-ui-final-v2.html:1997`）。两侧均抓到运行时。仅 `brand` 锚点几何可比，且 **brand 宽度 HTML=362 vs Android=358（Δw=-4dp，非裁剪轴，超 2dp 阈值）→ 状态 pass=false**，已如实计入 `violations`。hero/metrics 在 HTML 错误层中被替换、Android 仍保留，故不可比（不计锚点）。
- **tasks error/0-tasks**：同样 error fixture 触发 `PlatformTaskListSection.renderError()`（`PlatformTaskListSection.kt:220`）；HTML `?screen=tasks&state=error`。`head`、`search` 两锚点可比且 Δ=0；filters/meta/list 一侧缺失或不可比，row/footer/empty 隐藏。状态 pass=true，但仅 2/8 锚点。

### 2.2 单侧佐证（不计入 G4 配对）

- `states/tasks-normal-220-tasks/`：Android `tasks220` 模式（`DebugStateFixtures.kt:40`）实测可渲染 220 任务（dump+IR+截图），但 **HTML 原型无任务数 fixture、硬编码 48 行**，无法渲染 220，故不构成同态配对、不计覆盖，仅作为“Android 可渲染 / HTML 不可渲染”的证据。

---

## 3. Δ 与 CLIPPED 判定（按 §4）

### 3.1 tasks normal/48-tasks 的滚动裁剪（CLIPPED，只排轴不排节点）

`list` 与 `row` 是垂直滚动容器内节点，`diff-ir.js` 标 `heightChromeDependent=true`（高度受底部导航裁切，是 chrome 相关量，不是布局事实）。`g4_eval.py` 据此：

- **排除滚动轴 y/h**：
  - `list`：Δy=-1、Δh=-49（h 为底栏裁切量，不参与判定）；
  - `row`：Δy=-4、Δh=-46（同上）。
- **保留交叉轴 x/w 按 2dp 判定**：`list` x=0/w=0；`row` x=0/w=0 → 无违规。
- 节点本身**不排除**，仍计入 `anchors_measured=6`。
- 非滚动轴 `head.h=-1`（head 非滚动容器，h 参与判定）绝对值 1 ≤2，通过。

这与 2026-12-06 `EVIDENCE/2026-12-06/recheck/gate-normal/` 的 CLIPPED 裁定一致（旧证据仅作对照，本轮在 `states/` 重新抓取）。

### 3.2 非裁剪轴偏差

- home empty/0：brand 0、hero/metrics/empty 的 y=2（≤2，通过，处于阈值边界）。
- tasks empty/0：head/search/filters/meta/list/empty 的 x/y/w/h 均 ≤1。
- tasks error/0：head/search Δ=0。
- **home error/0：brand `w=-4` 为非裁剪轴违规（limit 2dp），状态 pass=false**；未被 CLIPPED 排除（brand 非滚动轴）。这是真实测得的 HTML/Android 错误态宽度差，不做放水。

### 3.3 覆盖计算（分母不缩）

- 分母：home 10 锚点 ×25 状态 = 250；tasks 8 锚点 ×25 = 200；合计 **450**（`g4_eval.py` 硬常量，本轮未改）。
- 分子：home 5（empty 4 + error 1）；tasks 14（normal 6 + empty 6 + error 2）；合计 **19**。
- 总覆盖 **19/450 = 0.042**；home 5/250=0.020，tasks 14/200=0.070。
- 基线 2026-12-06 为 16/450（home empty 4 + tasks normal 6 + tasks empty 6）；本轮 3 个基线状态全部在 12-08 重新抓取并复现 16 锚点，新增 error 两态 +3 锚点格 → 19。

> 注：`g4_eval.py --check` 自检里锁死的是 12-06 默认证据根的 16/11 基线；本轮**未运行 `--check`、未修改脚本**，改用 `--evidence-root EVIDENCE/2026-12-08/g4-states/states --json ...` 产出新账本。`--check` 与新 `--json` 互不影响，分母口径未动。

---

## 4. 未测状态（45 个）及原因分类

分类计数：**不可渲染 35、无运行时 10、设备不足 0、其他 0**。逐格完整原因（含源码引用）见 `state-manifest.json` 的 `cells[].reason`；下表为逐格分类。

| 路由 | screenState | dataFixture | 原因分类 |
|---|---|---|---|
| home | normal | 0-tasks | 不可渲染 |
| home | normal | 1-task | 不可渲染 |
| home | normal | 12-tasks | 不可渲染 |
| home | normal | 48-tasks | 不可渲染 |
| home | normal | 220-tasks | 不可渲染 |
| home | empty | 1-task | 不可渲染 |
| home | empty | 12-tasks | 不可渲染 |
| home | empty | 48-tasks | 不可渲染 |
| home | empty | 220-tasks | 不可渲染 |
| home | loading | 0-tasks | 无运行时 |
| home | loading | 1-task | 无运行时 |
| home | loading | 12-tasks | 无运行时 |
| home | loading | 48-tasks | 无运行时 |
| home | loading | 220-tasks | 无运行时 |
| home | error | 1-task | 不可渲染 |
| home | error | 12-tasks | 不可渲染 |
| home | error | 48-tasks | 不可渲染 |
| home | error | 220-tasks | 不可渲染 |
| home | denied | 0-tasks | 不可渲染 |
| home | denied | 1-task | 不可渲染 |
| home | denied | 12-tasks | 不可渲染 |
| home | denied | 48-tasks | 不可渲染 |
| home | denied | 220-tasks | 不可渲染 |
| tasks | normal | 0-tasks | 不可渲染 |
| tasks | normal | 1-task | 不可渲染 |
| tasks | normal | 12-tasks | 不可渲染 |
| tasks | normal | 220-tasks | 不可渲染 |
| tasks | empty | 1-task | 不可渲染 |
| tasks | empty | 12-tasks | 不可渲染 |
| tasks | empty | 48-tasks | 不可渲染 |
| tasks | empty | 220-tasks | 不可渲染 |
| tasks | loading | 0-tasks | 无运行时 |
| tasks | loading | 1-task | 无运行时 |
| tasks | loading | 12-tasks | 无运行时 |
| tasks | loading | 48-tasks | 无运行时 |
| tasks | loading | 220-tasks | 无运行时 |
| tasks | error | 1-task | 不可渲染 |
| tasks | error | 12-tasks | 不可渲染 |
| tasks | error | 48-tasks | 不可渲染 |
| tasks | error | 220-tasks | 不可渲染 |
| tasks | denied | 0-tasks | 不可渲染 |
| tasks | denied | 1-task | 不可渲染 |
| tasks | denied | 12-tasks | 不可渲染 |
| tasks | denied | 48-tasks | 不可渲染 |
| tasks | denied | 220-tasks | 不可渲染 |

### 4.1 分类口径与源码事实

**不可渲染（35 格）**——该 state+fixture 无法在 HTML 原型与 Android debug 包两侧同态呈现：

1. **HTML 原型无任务数 fixture**：`design/final/autotask-ui-final-v2.html` 的 URL 参数只有 `screen/state/orient/w/dev/theme`（L1877），全文无 `fixture/tasks/count` 参数；`taskData` 硬编码 48 行（L1428，计数 L1541），`normal` 固定渲染该数据集；`renderHomeEmpty`(L1902)/`renderTasksEmpty`(L1942) 固定归零；`loading/error/denied` 是与任务数无关的通用状态层（L1997/L1999/L2015）。
2. **Android debug 包 fixture 能力有限**：`app/src/debug/.../fixture/DebugStateFixtures.kt` 的 `files/ui_fixture.mode` 仅支持 `error`(L33)、`empty`(L34)、`idle`(L35)、`running`(L39)、`tasks220`(L40)、`tasks48`(L41)、`logs2000`(L42)，其余原样(L43)；**无 `tasks1`/`tasks12`，无 loading/denied 模式**。
3. 具体落点：
   - `empty` 态除 0-tasks 外的 1/12/48/220（两页共 8 格）：两侧 empty 都只能归零（HTML 固定空态、Android `empty` 固定 `tasks=[]`）。
   - `error` 态除 0-tasks 外的 1/12/48/220（两页共 8 格）：错误层取代数据，两侧均无法按任务数区分。
   - `normal` 态（9 格）：HTML normal 固定 48 行，无法呈现 0/1/12/220；Android 无 normal+0/1/12 模式；`home normal/48` 还存在 fixture 语义不对齐（HTML home 静态工作台 vs Android tasks48 任务列表数据）。
   - `denied` 态（10 格）：见下“无运行时/不可渲染”。

**无运行时（10 格，loading × 两页 × 5 fixture）**：Android 无持久 loading fixture；`PlatformTaskListSection.renderLoading()`(L211) 仅在首屏 init(L200) 瞬态显示，resume 后被 `render`(L203)/`renderError`(L220) 取代，无法稳定停留抓取；HTML 虽有 loading 骨架，但缺同态 Android 运行时，不能配对。

**不可渲染（denied，10 格）**：Android 平台页**未实现 denied 整态**。home 仅有可关闭通知横幅 `workbench_notification_banner`，按 `NotificationManagerCompat.areNotificationsEnabled()` 显隐（`PlatformWorkbenchSection.kt:366-367`）；本轮用 `adb shell pm revoke ... POST_NOTIFICATIONS` 实证：撤销后仅出现该横幅（证据 `probes/home-denied-0-tasks-android.xml` / `.png`），与 HTML `?state=denied` 通用整层（L1999）结构不可比；tasks 无权限 denied 态。

**设备不足（0 格）**：模拟器最终成功启动并完成全部抓取，无设备能力阻塞。指定的 `-gpu swiftshader_indirect` 在本机两次于 Vulkan 初始化崩溃（exit 0xC0000005，`No physical devices available`），改用同 AVD、同系统镜像的 `-gpu swiftshader -feature -Vulkan` 后正常（详见 §6），不影响测量有效性。

**其他（0 格）**：无。

---

## 5. 复现命令（PowerShell，仓库根目录）

```powershell
# 1. 启动模拟器（指定参数在本机崩溃，回退参数见 §6）
& "E:\Program Files\Android\SDK\emulator\emulator.exe" -avd BusBench_Clean -no-window -no-audio `
  -no-snapshot-save -gpu swiftshader -feature -Vulkan -no-boot-anim -no-snapshot
# 2. 等待 boot
& C:\Users\Administrator\tools\adb\platform-tools\adb.exe wait-for-device
# 3. 安装已有 debug 包（不触发 gradle）
& C:\Users\Administrator\tools\adb\platform-tools\adb.exe -s emulator-5554 install -r `
  app\build\outputs\apk\debug\app-debug.apk
# 4. 对每个状态：写 fixture -> 重启 Activity -> dump + screencap
adb -s emulator-5554 shell "run-as top.xjunz.tasker sh -c 'echo -n empty > files/ui_fixture.mode'"
adb -s emulator-5554 shell am force-stop top.xjunz.tasker
adb -s emulator-5554 shell am start -n top.xjunz.tasker/.ui.platform.PlatformMainActivity --es platform_route home
adb -s emulator-5554 shell uiautomator dump /sdcard/<name>.xml
adb -s emulator-5554 pull /sdcard/<name>.xml states/<name>/<name>-android.xml
adb -s emulator-5554 shell screencap -p /sdcard/<name>.png
adb -s emulator-5554 pull /sdcard/<name>.png states/<name>/<name>-android.png
# 5. 抽 IR + diff（HTML 用 extract-html.js，Android 用 extract-android-runtime.js）
node tools/ui-ir/extract-html.js --contract design/final/contract/home.contract.json `
  --url "file:///<repo>/design/final/autotask-ui-final-v2.html?screen=home&state=empty&theme=dark&w=390&dev=0" `
  --width 390 --height 844 --state empty --fixture 0-tasks --theme dark --out states/<name>/<name>-html.json
node tools/ui-ir/extract-android-runtime.js --contract design/final/contract/home.contract.json `
  --dump states/<name>/<name>-android.xml --state empty --fixture 0-tasks --theme dark --out states/<name>/<name>-android.json
node tools/ui-ir/diff-ir.js --html states/<name>/<name>-html.json --android states/<name>/<name>-android.json `
  --y-origin brand --out states/<name>/diff-<name>.json
# 6. 重算总体（分母 450 不变；不改 g4_eval.py）
python tools/ui-ir/g4_eval.py --evidence-root EVIDENCE/2026-12-08/g4-states/states `
  --json EVIDENCE/2026-12-08/g4-states/g4-state.json
python EVIDENCE/2026-12-08/g4-states/build_state_manifest.py
```

---

## 6. 环境与偏差记录（诚实）

- **模拟器 GPU 参数偏差**：任务指定 `-gpu swiftshader_indirect`，在本机（Microsoft Basic Render Driver，无物理 GPU）两次启动均在 Vulkan 初始化阶段崩溃（`emulator-35.6.11`，exit code 1073741845 / 0xC0000005，日志 `VkCommonOperations: No physical devices available`）。为完成测量，改用**同一 AVD `BusBench_Clean`、同一 android-36 系统镜像**的 `-gpu swiftshader -feature -Vulkan`（禁用 Vulkan、走 SwiftShader GLES），`sys.boot_completed=1` 正常启动。该偏差只影响渲染后端，不影响 dump/IR 几何口径；截图为软件渲染结果。
- **视口对齐**：AVD 物理面板 1080x2400@420dpi；`wm size`/`wm density` 已被 2026-12-05 运行持久化为 `390x844 / 160`（本轮 `wm size` 读到 Override 390x844、Override density 160），`screencap` 实测 390x844，与 HTML 390x844 dsf=1 对齐。
- **APK**：`app/build/outputs/apk/debug/app-debug.apk`（`top.xjunz.tasker` versionName `2.1.0-fusion-debug`，`DEBUGGABLE`，`run-as` 可用），`adb install -r` 成功；未重新 gradle 构建（避免与并行签名构建抢锁）。
- **fixture 清理**：测量结束后删除模拟器内 `files/ui_fixture.mode` 并 `adb emu kill`（见收尾），不留残留进程。

## 7. 边界遵守

- 未改 `docs/board/` 任何文件、未改 `STATE.json`/`HANDOFF.md`/`STATUS.md`/`docs/00-canon/`；未 `git add/commit/push`；未删除任何文件；未改 `app/src` 业务代码与 `tools/ui-ir/g4_eval.py`（仅新增本目录证据与 `build_state_manifest.py`）。
- 像素校准见 `../pixel-calibration/REPORT.md`；像素分数在转正前不作为 accepted 依据，`g4-state.json` 的 `pixel` 块仍为工具生成的 `NOT_MEASURED`。
