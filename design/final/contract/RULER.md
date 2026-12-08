# RULER · 原型保真分（Prototype Fidelity Score）

> 四因子尺子。**先定公式，不先定分数。** 四因子未齐或覆盖不足时，总分固定输出 `NOT MEASURED`，看板显示明细卡而不是一个猜出来的数。
> 配套：`docs/governance/MEASUREMENT-RULES.md`（G1–G5 与分母规则）、`design/final/contract/thresholds.json`（数值）。

## 1. 为什么是这四个因子

"原型像不像"不能用一个像素差概括。参考方法的四分法把"像不像"拆成四件可分别取证的事：

| 因子 | 回答 | 权重 | 为什么这个权重 |
|---|---|---|---|
| 结构 structure | 原型里的锚点，在生产上有没有对应对象 | 0.30 | 结构错=功能错位，权重最高 |
| 像素 pixel | 同数据态整图差多少 | 0.30 | 观感与信息密度的直接度量 |
| 覆盖 coverage | 声明状态里有多少真的测过 | 0.20 | 防止"一张默认图代表全状态" |
| 资产 assets | 图标/字体/token/动效是否同源 | 0.20 | 决定长期一致性与换肤能力 |

## 2. 公式

```
RULER = 0.30·structure + 0.30·pixel + 0.20·coverage + 0.20·assets
```

每个因子都是 0–100，且必须同时报告 `numerator / denominator / coverage / source / as_of / status`。

### 2.1 structure

```
structure = bound_anchors / total_anchors × 100
```
- 分子：G3 中被判为 direct/component/layout/series/dynamic 且 target 可解析的锚点数（`*.bindings.json` 的 `summary.bound`）。
- 分母：契约 `order[]` 全部锚点（当前 18）。
- `exempt` 与 `unknown` 都不进分子，分母不缩。
- 因子覆盖 = 有契约的面 / 63。

### 2.2 pixel

```
pixel = 100                                    if ssim ≥ 0.97
      = clamp((ssim − 0.90) / 0.07 × 100, 0, 100)   if ssim < 0.97
```
- 每面取"同数据态 + 同视口"下 SSIM 的中位数；无同态证据的面不参与。
- 阈值 0.97 为 **provisional_uncalibrated**，此映射同样是草稿；**校准前 pixel 因子只能输出 NOT MEASURED / PROVISIONAL，不得进总分**。
- 禁止使用 Sleepware 的 12%（那是百分比 diff，口径不同）。

### 2.3 coverage

```
coverage = 有有效几何证据的 (面 × 状态) / 声明的 (面 × 状态) × 100
```
- 声明状态 = 契约 `screenState × dataFixture`（当前每页 25）。
- `CLIPPED` 轴按 §4 规则只排除该轴，节点仍计入分母。
- 未跑状态计入分母、不计入分子（这就是"不缩分母"）。

### 2.4 assets

```
assets = mean(icon_map, token, font, motion)     # 四子项各 25%
```
- `icon_map` = 原型使用的图标中，有生产映射的比例（`tools/check_icon_map.js` 输出）。
- `token` = 原型颜色/圆角/间距中，能在 `design/final/tokens.json` 找到同名 token 的比例。
- `font` = 原型字体族在 `tokens.json` 与 Android 侧都有对应（含 fallback）的比例。
- `motion` = 原型声明的动效类别中，生产有调用点的比例（`Motion.kt`）。
- 任一子项未测 → 该子项 NOT MEASURED → 因子输出 PARTIAL，不参与总分。

## 3. 总分启用闸门

总分只在下列条件**全部**满足时才输出数字，否则一律 `NOT MEASURED`：

1. 四个因子都不是 NOT MEASURED；
2. 每个因子的覆盖 ≥ 90%（面级）；
3. pixel 已从 provisional 转正（≥3 面同态同视口校准并存证）；
4. 数据 `as_of` 与 `head` 与本次快照一致。

## 4. 当前取值（2026-12-08 V1.1，head a35d282；数据 head 以 data JSON 的 `head` 为准）

| 因子 | 值 | status | 依据 / 缺什么 |
|---|---|---|---|
| structure | `100`（28/30 锚点 bound） | PARTIAL | 3 份机器契约 / 63 面（templates 本轮立契约），面级覆盖 3/63=4.8% → 远低于 90% 闸门 |
| pixel | `NOT MEASURED` | provisional | 3 对同态同视口实测 SSIM 0.629/0.581/0.732 全部 <0.97，阈值不转正（`EVIDENCE/2026-12-08/pixel-calibration/`） |
| coverage | `4.2%`（19/450 状态格） | 分母已定、覆盖不足 | 50 个声明状态实测 5 个；45 个因两侧 fixture 能力不对称 NOT MEASURED（`EVIDENCE/2026-12-08/g4-states/`） |
| assets | `PARTIAL` | 2/4 子项有数 | icon_map 与 motion 有现成门禁输出；token/font 比例未算 |
| **RULER** | **`NOT MEASURED`** | 闸门未过（pixel 未转正 + 面级覆盖 4.8% < 90%） | 不合成、不猜测 |

> 口径提醒：structure 的 100 只代表"已有契约的锚点 100% 绑定"，不是面级完成度；面级覆盖单独看 `machine_contracts / 63`。

## 5. 反模式

- 四因子只测一个就乘权重出总分；
- 用平均像素差替换 SSIM 还叫同一个名字；
- 把"可见态覆盖"当 coverage 分母；
- pixel 未校准就把数写进治理账面；
- 为了让分数好看，改权重或删失败面。
