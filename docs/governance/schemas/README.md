# 任务包契约（.xtsk / .xtsks）

> 状态：**P1-01 已完成**（2026-12-02）
> 权威结构：`task-package.schema.json`；入口：`xtsk.schema.json`、`xtsks.schema.json`。
> 校验器：`node tools/governance/validate_xtsk.js`。
> 本文件只定义**包结构**；不改变 `tasker-engine` 的 applet 语义，不改变现有导入/导出行为。

## 1. 两层格式

| 层 | 形态 | 当前状态 | 兼容性 |
|---|---|---|---|
| v1 legacy | `.xtsk` = `{f,m}`；`.xtsks` = 若干 `.xtsk` 的 zip，无清单 | 现有 5 个预置任务；App 现在就能读 | 永久保留；新 App 必须继续读 v1 |
| v2 manifest | `.xtsk` 顶层多一个可选 `pkg`；`.xtsks` 多一个 `manifest.json` | 结构已定义并通过自测；App 读取改造在 P1-04 / P2 接 | 新 App 读 v2；v2 包声明 `min_app_version`，旧 App 不保证能读 |

**关键约束**：v2 不是替换 v1，而是**可选增强**。没有 `pkg` / `manifest.json` 的包仍按 v1 处理，不能因为缺清单而拒绝导入。

## 2. `.xtsk` 单任务结构

```json
{
  "f": { "id": 46384, "r": 2, "e": [] },
  "m": {
    "ti": "任务标题",
    "ty": 0,
    "d": "任务说明",
    "c": 1793713907241,
    "m": 1794067200000,
    "v": 19,
    "s": 1633947004
  },
  "pkg": { }
}
```

| 字段 | 必填 | 说明 |
|---|---|---|
| `f` | 是 | 根 applet 树；递归节点见 §4 |
| `m` | 是 | 任务元数据；`ti` 标题、`s` CRC32 校验和必填 |
| `m.ty` | 否 | `0` 常驻，`1` 单次；缺省按 `0` |
| `m.v` | 否 | 生成该任务的 App versionCode；v1 旧任务可能缺失，缺省 `0` |
| `m.d` | 否 | 描述 |
| `m.c` / `m.m` | 否 | 创建/修改时间戳；缺省 `-1` |
| `m.a` | 否 | 作者 |
| `m.p` | 否 | 是否预置任务 |
| `m.g` | 否 | 分组名；不参与 checksum |
| `m.sig` | 否 | 订阅的信号名列表；不参与 checksum |
| `pkg` | 否 | v2 包清单；Kotlin 读取器 `ignoreUnknownKeys=true`，旧 App 会忽略 |

`m.s` 必须等于 `taskChecksum({f,m})`。校验器直接复用 `tools/xtsk.js` 的算法，与 Android `AppletChecksum` 对齐。

## 3. `.xtsks` 包结构

`.xtsks` 是 zip。v1 只包含若干 `*.xtsk`；v2 额外包含一个 **`manifest.json`**（固定文件名，放在 zip 根）。

```text
presets-v2.xtsks
├── manifest.json
├── bn_0_dump.xtsk
├── bn_1_probe.xtsk
└── ...
```

### 3.1 `manifest.json` 必填字段

| 字段 | 类型 | 说明 |
|---|---|---|
| `format` | string | 固定 `autotask.xtsks` |
| `format_version` | int | 当前 `2`；校验器对更高版本给 WARNING |
| `package_id` | string | 包唯一 ID，`[A-Za-z0-9._:-]{3,128}` |
| `package_version` | string | 语义化版本，如 `1.0.0` |
| `min_app_version` | int | 最低 App versionCode；高于当前 App 时 WARNING |
| `target_app_version` | int | 目标 App versionCode；必须 ≥ `min_app_version` |
| `created_at` | string | ISO-8601 时间 |
| `compatibility` | object | `min_engine_version` / `max_engine_version` / `backward_compatible` |
| `signature` | object | 签名位，见 §6 |
| `tasks` | array | 每个 `.xtsk` 一条，见 §3.2 |
| `files` | array | 每个 `.xtsk` 的文件名 / SHA-256 / 字节数 |

可选：`author`、`source`、`license`、`parameters`、`permissions`、`risk`。

### 3.2 `tasks[]` 条目

```json
{
  "file": "bn_0_dump.xtsk",
  "title": "BN-导出控件树(手动)",
  "task_type": 1,
  "checksum": 1633947004,
  "risk": "high",
  "parameters": []
}
```

校验器会把 `title` / `task_type` / `checksum` 与真实 `.xtsk` 逐条比对；不一致即 FAIL。

### 3.3 `files[]` 条目

```json
{ "name": "bn_0_dump.xtsk", "sha256": "<64 hex>", "size": 1234 }
```

`manifest.json` 自己不进入 `files`；其余每个 `.xtsk` 必须且只能出现一次。SHA-256 按 zip 内**解压后的字节**计算。

## 4. applet 节点

```json
{
  "id": 46807,
  "r": 2,
  "en": true,
  "i": false,
  "vs": { "0": "文本" },
  "rft": { "3": "当前窗口" },
  "rfc": { "0": "当前窗口" },
  "c": "注释",
  "e": []
}
```

| 字段 | 必填 | 说明 |
|---|---|---|
| `id` | 是 | applet 注册 ID，非负整数 |
| `r` | 否 | relation：`0` AND / `1` OR / `2` ANYWAY；缺省 `0` |
| `en` | 否 | 是否启用；缺省 `true` |
| `i` | 否 | 是否取反；缺省 `false` |
| `v` | 否 | 旧版序列化参数，仅 v16 以前兼容 |
| `c` | 否 | 注释 |
| `vs` | 否 | 参数值 map：数字键 → 字符串值 |
| `rft` | 否 | referent 声明 map |
| `rfc` | 否 | referent 引用 map |
| `e` | 否 | 子节点数组；递归 |

`vs` / `rft` / `rfc` 的键必须是数字字符串；值必须是字符串。未知字段允许出现，保证向前兼容。

## 5. 参数声明（`pkg.parameters` / `manifest.parameters`）

```json
{
  "name": "amount",
  "type": "int",
  "required": true,
  "default": 5,
  "min": 1,
  "max": 1000,
  "description": "下单金额（U）"
}
```

| 字段 | 必填 | 说明 |
|---|---|---|
| `name` | 是 | `[A-Za-z_][A-Za-z0-9_]*` |
| `type` | 是 | `string` / `int` / `bool` / `float` / `enum` |
| `required` | 是 | 是否必填 |
| `default` | 否 | 默认值，类型应与 `type` 一致 |
| `description` | 否 | 人类可读说明 |
| `values` | 否 | `type=enum` 时的候选值 |
| `min` / `max` | 否 | 数值范围 |

参数声明是**包级契约**，不替代 applet 的 `vs`；运行时仍以 `vs` 为准。P1-01 只定义结构，参数注入/校验在后续任务接。

## 6. 签名位

```json
{
  "algorithm": "none",
  "key_id": "none",
  "value": "",
  "signed_at": "2026-12-02T00:00:00Z"
}
```

| 字段 | 必填 | 说明 |
|---|---|---|
| `algorithm` | 是 | `none` / `sha256` / `ed25519` |
| `key_id` | 是 | 密钥标识；未签名时填 `none` |
| `value` | 是 | Base64 签名值；未签名时为空字符串 |
| `signed_at` | 否 | 签名时间 |

P1-01 **只留位，不实现密码学验证**。`algorithm != none` 且 `value` 为空 → FAIL；已填签名 → 校验器给 WARNING，明确“尚未做密码学验证”。正式签名与密钥管理在 P4-02。

## 7. 兼容规则

1. **v1 永久可读**：没有 `pkg` / `manifest.json` 的包不报错，按 legacy v1 处理。
2. **v2 向后兼容**：`pkg` 是 `.xtsk` 顶层新增键，旧 App 的 `ignoreUnknownKeys` 会忽略；`.xtsks` 的 `manifest.json` 需要新 App 跳过该 entry，旧 App 不保证。
3. **`min_app_version`**：小于当前 App 才允许静默导入；大于当前 App 时校验器给 WARNING，App 侧应给“需要升级”提示。
4. **`format_version`**：当前 `2`；更高版本只 WARNING，不硬拒绝，便于前向试验。
5. **`backward_compatible`**：包作者声明；`false` 表示不保证旧 App 行为，导入前应提示。
6. **未知字段**：所有对象允许未知字段；新字段不得改变旧字段语义。

## 8. 怎么验

```powershell
# 现有 5 个预置任务（legacy v1）+ 自动生成 v2 bundle + 单任务 pkg
node tools/governance/validate_xtsk.js app/src/main/assets/presets.xtsks --self-test
```

预期：

```text
[PASS] presets.xtsks — 5 task(s), legacy v1
[INFO] presets.xtsks — no manifest.json; legacy v1 bundle ...
[PASS] presets-v2.xtsks — 5 task(s), v2 manifest
[PASS] single-with-pkg.xtsk — 1 task, "BN-导出控件树(手动)"
---
SUMMARY: tasks 11 / warnings 0 / result PASS
```

自测产物在 `build/governance/xtsk-v2-selftest/`，是生成物，不提交。

负向验证（手工）：

```powershell
# 把 manifest.files[0].sha256 改成 64 个 0，再跑校验器，应 FAIL
node tools/governance/validate_xtsk.js build/governance/xtsk-v2-selftest/bad-hash.xtsks
```

## 9. 非目标

- 不改 `tasker-engine` 的 applet 语义、checksum 算法、序列化字段。
- 不改现有 `.xtsk` / `.xtsks` 的导出行为；v2 由后续任务接入。
- 不做签名算法实现、密钥托管、证书链。
- 不把 `manifest.json` 当成运行时任务；它只是包级元数据。
