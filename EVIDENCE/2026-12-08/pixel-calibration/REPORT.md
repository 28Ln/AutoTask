# 像素校准报告（3 对同数据态 / 同视口 HTML vs Android）

- 日期：2026-12-08（Asia/Shanghai）
- 账本：`calibration.json`（schema `autotask.pixel-calibration/v1`，`accepted=false`）
- 计算脚本：`compute_ssim.py`（纯 numpy + PIL 自实现 SSIM，可复现）
- 阈值：provisional SSIM **0.97**（`design/final/contract/thresholds.json`，状态 `provisional_uncalibrated`）

> **结论（诚实）：3 对实测 SSIM 分别为 0.629 / 0.581 / 0.732，全部远低于 0.97。因此保持 `provisional_uncalibrated`，不建议把 0.97 从 provisional 转正式；像素分数在转正前不得作为 accepted 依据。** 差异来自系统 chrome、全局偏移、字体/密度、行组件设计与 fixture 数据，详见 §4。

---

## 1. 三对样本（同数据态、同视口 390×844、dark）

| 对 | route | state | fixture | HTML 截图 | Android 截图 | SSIM（灰度） | SSIM（RGB 均值，诊断） | ≥0.97 |
|---|---|---|---|---|---|---|---|---|
| pair1 | home | empty | 0-tasks | `pair1-home-empty-0-tasks-html.png` | `pair1-home-empty-0-tasks-android.png` | **0.629341** | 0.631879 | 否 |
| pair2 | tasks | normal | 48-tasks | `pair2-tasks-normal-48-tasks-html.png` | `pair2-tasks-normal-48-tasks-android.png` | **0.580776** | 0.583033 | 否 |
| pair3 | tasks | empty | 0-tasks | `pair3-tasks-empty-0-tasks-html.png` | `pair3-tasks-empty-0-tasks-android.png` | **0.731915** | 0.733414 | 否 |

选样理由：任务建议的三对最可比面-状态——home empty/0-tasks、tasks normal/48-tasks、tasks empty/0-tasks；三者都有本轮真实 Android 模拟器截图与 HTML 截图，且数据态一致（empty=0 任务；normal=48 任务）。

## 2. 截图方法

- **HTML**：headless Chrome `C:\Program Files\Google\Chrome\Application\chrome.exe`（Google Chrome 158.0.8127.108），`--headless=new --force-device-scale-factor=1 --window-size=390,844 --virtual-time-budget=7000`，URL 带 `?screen=<route>&state=<state>&theme=dark&w=390&dev=0`；PIL 校验输出均为 **390×844**。
- **Android**：BusBench_Clean 模拟器（android-36，`-gpu swiftshader -feature -Vulkan` 软件渲染），`wm size/density` 覆盖为 390×844/160；`adb shell screencap -p` 到设备后 `adb pull`（PNG 与 `exec-out screencap -p` 等价），PIL 校验 **390×844**。
- 两侧均为 dark 主题、同一数据 fixture；未做裁剪、未做平移搜索、未做缩放（`resize_to_viewport=false`）。

## 3. SSIM 实现参数（numpy 自实现，标准公式）

- 色彩：主指标灰度（ITU-R BT.601 权重 0.299/0.587/0.114）；另算 RGB 三通道平均作诊断（与灰度接近，说明结论不依赖色彩空间选择）。
- 窗口：**8×8 均匀盒式滤波**（box mean，积分图向量化），`reflect` 边缘填充，输出与原图同尺寸。
- 常数：标准 SSIM `C1=(0.01·255)²=6.5025`、`C2=(0.03·255)²=58.5225`。
- 公式：
  \[
  \mu_x=box(x),\ \mu_y=box(y);\quad
  \sigma_x^2=box(x^2)-\mu_x^2,\ \sigma_y^2=box(y^2)-\mu_y^2,\ \sigma_{xy}=box(xy)-\mu_x\mu_y
  \]
  \[
  SSIM=\frac{(2\mu_x\mu_y+C_1)(2\sigma_{xy}+C_2)}
  {(\mu_x^2+\mu_y^2+C_1)(\sigma_x^2+\sigma_y^2+C_2)}
  \]
  全图像素均值；方差负值截断为 0。
- 自检：同一图与自身 SSIM=1.000000（实现正确）。
- 口径说明：本指标是**全图、逐像素、无对齐**的保守 SSIM，包含系统 chrome 与 fixture 数据差异；它不是“纯内容布局 SSIM”。即便如此三对仍远低于阈值，故“保持 provisional”的结论稳健。

## 4. 差异来源初判（目视比对 6 张截图）

1. **系统/原型 chrome 差异（全图 SSIM 权重最大）**
   - HTML 顶部是模拟 iOS 状态栏（`09:41` + 黑色灵动岛/刘海），Android 是真实模拟器状态栏（`07:12`、5G、电池、通知图标）；其下 A11Y/ENGINE/SIGNAL/QUEUE 状态条文案与图标也不同。
   - 底部导航：HTML 为 **3 tab**（工作台/任务/模板，居中胶囊指示），Android 为 **4 tab**（工作台/任务/模板/工具，工作台背后紫色胶囊）；图标与标签不同。
2. **全局纵向偏移（逐像素 SSIM 对平移敏感）**
   - 内容 y 原点不一致：diff 坐标空间显示 home brand 原始 y HTML=70 / Android=90，tasks head HTML=84 / Android=100，约 **16–20px** 差，源于状态栏/顶栏高度与密度；全图 SSIM 未做平移对齐。
3. **字体族 / 字重 / 字号**
   - HTML hero“手机在跑，你在掌控。”用更粗更大的展示字体；Android 为 Roboto 系、字重/字号略小；任务标题、计数、chip、行元信息字号与行高也有差异。UIAutomator 不暴露 sp 字号，本轮未做字体级 1:1 判定（沿用 2026-12-05 的 font unknown WARN）。
4. **密度 / 边距 / 卡片结构**
   - home 指标卡 HTML 第 4 张（RESIDENT）被右边缘裁切（横向溢出），Android 4 张完整；
   - tasks 行卡片结构不同：HTML 左侧“常”字圆角徽标、右侧信息被裁切；Android 为紫色圆形“示”头像 + `READY/未运行/三点`；
   - chip 计数不同（HTML 常驻37/一次性11/异常2；Android 常驻32/一次性16/异常0），Android chip 横向滚动、第 5 个在视口外。
5. **fixture 数据内容（数据夹具差异，非布局几何差异）**
   - HTML `taskData` 为“京东每日签到/常驻 37/100%”样例；Android `tasks48` 为“示例任务 N/常驻 32/未运行”。文本与行内容不同会拉低像素 SSIM，但 2026-12-05 已裁定为数据夹具差异而非组件结构差异。
6. **图标 / 配色 / 安全区细节**
   - home brand 右侧 HTML 无太阳/铃铛，Android 有；空态图标、按钮圆角/描边、底部安全区与导航背景存在差异。

## 5. 处置建议（不擅自转正）

- **保持 `provisional_uncalibrated`**：实测 0.629 / 0.581 / 0.732 均 <0.97，不满足“3 对都 ≥0.97”的转正条件；`calibration.json.accepted=false`，`g4-state.json` 的 `pixel` 块仍为工具生成的 `NOT_MEASURED`。
- 阈值 0.97 在当前全图、含 chrome/数据的口径下明显不可达；若要继续校准，建议（需负责人决策，不在本轮擅自做）：
  1. 先统一 chrome（隐藏/对齐模拟状态栏与底部导航，或裁剪到内容区并做平移对齐后再算 SSIM）；
  2. 两侧使用**同一 fixture 数据**（HTML 侧目前无任务数参数，需先补 fixture 开关或对齐样例数据）；
  3. 修字体族/字号/密度/行卡片结构差异后重测，再决定阈值重定或差异修复；
  4. 校准过程不得把 provisional 分数写成 accepted 依据。

## 6. 证据清单

- 6 张 PNG：`pair1-home-empty-0-tasks-{html,android}.png`、`pair2-tasks-normal-48-tasks-{html,android}.png`、`pair3-tasks-empty-0-tasks-{html,android}.png`
- `calibration.json`（逐对 SSIM、参数、截图路径、as_of、status、accepted=false）
- `compute_ssim.py`（可复现脚本，`python compute_ssim.py` 重算）
- 同源运行时证据（dump/IR/diff）在 `../g4-states/states/<pair>/`。
