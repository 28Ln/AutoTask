# 测量规则（Measurement Rules）· G1–G5 · 2026-12-08

> 本文件是 AutoTask 的唯一"尺子"定义。**数值以 `design/final/contract/thresholds.json` 为准，语义以本文件为准**；两者冲突时先修文件再判定，不允许"按口头口径判"。
> 改阈值 = 改尺子：必须同时改 `thresholds.json` + 本文件，并在文末"变更记录"加一行（谁批、何时、为什么）。

## 1. G1–G5 每一级"什么算过"

| 阶段 | 名称 | 通过条件 | 机器产物 |
|---|---|---|---|
| G1 | 测量 | 真实视口下产出 IR 快照（`autotask.ui-ir/v1`），`route / screenState / dataFixture / theme / viewport` 五元组齐全，路径与尺寸可复现 | `html-*.json`、`android-*.json` |
| G2 | 契约 | `design/final/contract/<route>.contract.json`：roles/components/states/tolerances 写清，锚点集合（`order[]`）冻结 | `*.contract.json` |
| G3 | 绑定 | 每个锚点有**唯一**归属类，且 target 可解析到真实生产对象；见 §3 | `*.bindings.json` + `bind_anchors.py --check` |
| G4 | 几何 | 见 §4：声明状态全部有测量 + 锚点覆盖 ≥95% + 非裁剪轴关键偏差 ≤2dp | `g4-state.json` |
| G5 | 验收 | 状态/行为/可访问性证据齐全 **且** 同数据态像素过门（当前像素门未校准，因此 G5 尚不可产生） | 无（尚未定义器物） |

**`accepted=true` 只能由 G5 产生。** 结构 PASS、几何 PASS、到 G4，三者都不等于 accepted；当前全仓 `accepted=false`，这是正确状态，不是缺陷。

## 2. 分母规则（不缩分母）

1. 面分母 = 63 面（`docs/board-data/surfaces.json`），含 `no_prototype` 与 `deprecated`；deprecated 不进分子，但仍在清单里可见。
2. 锚点分母 = 契约 `order[]` 全部锚点（当前 18）。
3. **状态分母 = 契约 `stateModel.screenState` × `dataFixture` 的交叉乘积**（当前每页 25），逐状态独立评测；未跑 = `NOT MEASURED`，不得剔除、不得换小分母。
4. "可见态覆盖""跑过的状态占比"只能作为**诊断列**，不能替代上式。
5. 一个数字只有一个来源：页面/报告只能引用 `docs/board-data/*.json` 与 `EVIDENCE/` 下的产物，不得二次手算。

## 3. G3 绑定（六分类 + exempt）

每个锚点**只归一类**：

| class | 含义 | 计 bound | 必填 |
|---|---|---|---|
| `direct` | 原型选择器直接对应一个生产 view id | 是 | target=真实 view id |
| `component` | 对应一个共享组件/自定义 View（经组件封装） | 是 | target=组件类或 id |
| `layout` | 对应容器/间距/栅格的布局约束，不是单一控件 | 是 | target=布局 id 或 layout 文件节点 |
| `series` | 对应列表/重复行（一个锚点代表 N 行） | 是 | target=item 模板/Adapter 行 |
| `dynamic` | 运行时注入、非静态布局 | 是 | target=注入点 + note |
| `exempt` | 明确不参与绑定的缺陷锚点 | **否** | reason + approver + expires(YYYY-MM-DD)，三项缺一即无效 |
| `unknown` | 无法判定 / target 找不到 | **否** | note 说明原因 |

- `bound` = direct + component + layout + series + dynamic 中 target 可解析者之和。
- **exempt 与 unknown 一律不计入 bound**，分母不因此缩小。
- exempt 到期即失效，必须重新裁决或改回实际分类。
- 校验：`python tools/ui-ir/bind_anchors.py --check`（集合对齐、class 合法、exempt 三字段、unknown 有 note、target 可解析）。

## 4. G4 几何（2dp + 滚动裁剪）

1. **分母**：契约全部锚点 × 全部声明状态，逐状态跑；未测量标 `NOT MEASURED`。
2. **覆盖**：该状态有有效几何证据的锚点数 / 该状态锚点总数。页面级覆盖 = 有测量锚点并集 / 18。
3. **偏差阈值：关键偏差 ≤2dp（非裁剪轴）。**
   - 滚动容器内的节点：交叉轴按 2dp。
   - 滚动轴：**只有当节点完全可见、且 offset 与原型快照一致时**才参与比较；否则标 `CLIPPED`，并记录 ①原因 ②截图证据路径。
   - `CLIPPED` **只排除该轴，不排除节点，不放宽到 4dp**。
4. **工具容差与账本阈值分离**：`tools/ui-ir/diff-ir.js` 的 4dp 是**工具**容差（防止抖动误报），**不是**账本判定；账本一律 2dp。禁止为了让断言通过而改工具阈值。
5. **G4 通过** = 该页所有声明状态都有测量 **且** 覆盖 ≥95% **且** 非裁剪轴最大偏差 ≤2dp。
6. 评测器：`python tools/ui-ir/g4_eval.py`，产物 `EVIDENCE/<date>/g4-eval/g4-state.json`。

## 5. 像素门槛（provisional）

- 指标：**SSIM ≥ 0.97**，状态 `provisional_uncalibrated`。
- 用途：**只用于候选排序**，`can_produce_accepted=false`，永远不能把 `accepted` 置 true。
- 校准前：账本里像素列只能写 `NOT MEASURED` 或 `PROVISIONAL`，**不写分数**。
- 转正条件：至少 **3 个面** 在 **同数据态 + 同视口** 下完成校准并存证（`EVIDENCE/<date>/pixel-calibration/`）。
- **Sleepware 的 12% 不得进入 AutoTask 任何配置、页面或报告。**

## 6. 三个交付标志（默认 false，证据未闭环不得 true）

| 标志 | 为 true 的条件 |
|---|---|
| `formal_release_ready` | 干净 tag 构建的**已签名** release 产物；版本/构建号明确；干净设备可安装；P0 验收关闭；有 release notes 与回滚路径 |
| `controlled_handoff_ready` | 干净 clone + 文档可复现构建/测试/看板；无本地专属依赖；证据链接可解析；第二操作者可独立跑完验收 |
| `installer_signed` | release APK/AAB 用**非 debug** keystore 签名；`apksigner verify` 通过；证书 SHA-256 入账；`debug.keystore` 不算 |

任何一项缺证据只能保持 false，并在治理账面写"缺什么"。

## 7. 原型分（RULER）

原型保真分按 `design/final/contract/RULER.md` 的四因子（结构/像素/覆盖/资产）计算。**四因子未齐不合成总分**，缺失因子写 `NOT MEASURED`；未启用前，看板显示 `NOT MEASURED` 卡，不显示猜测值。

## 8. 变更记录

| 日期 | 变更 | 批准 | 说明 |
|---|---|---|---|
| 2026-12-08 | 首次定尺：G3 六分类、G4 分母/2dp/CLIPPED、像素 provisional SSIM 0.97、三标志定义 | 项目负责人（2026-12-08 授权） | 12% 明确排除；4dp 仅为工具容差 |
