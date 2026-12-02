# 任务包兼容矩阵（P1-04）

> 只记录**已验证**的读取/写入能力，不把“结构校验通过”写成“App 能导入”。
> 当前基线：App `2.1.0-fusion`（versionCode 19），`main` @ `879fef9`，2026-12-02。

## 1. 格式 × App 能力

| 包格式 | 结构版本 | App 读取 | App 写入 | `tasker-engine` 依赖 | 结论 |
|---|---|---|---|---|---|
| 单任务 `.xtsk` legacy `{f,m}` | v1 | 是；`TaskImporter` 直接按 `XTaskDTO` 解析 | 是；现有导出仍是 v1 | 无 | **生产可用** |
| 单任务 `.xtsk` + 顶层 `pkg` | v2 | 是；`Json { ignoreUnknownKeys = true }` 忽略 `pkg` | 否；导出不带 `pkg` | 无 | **向前兼容**，但 App 不消费清单字段 |
| `.xtsks` legacy zip（若干 `.xtsk`） | v1 | 是；`TaskStorage` / `TaskImporter` 逐 entry 解析 | 是 | 无 | **生产可用** |
| `.xtsks` v2 zip + 根 `manifest.json` | v2 | **否**；当前实现把每个 entry 当 `.xtsk` JSON，`manifest.json` 会解析失败/被跳过 | 否 | 无 | 仅 `validate_xtsk.js` 结构校验通过；**App 导入未接** |
| 任意格式 + `signature` | v1/v2 | 否；签名位只保留，不做密码学验证 | 否 | 无 | **未实现**，不得声称已签名 |

## 2. 版本字段规则

`.xtsks` v2 的 `manifest.json` 定义了以下版本字段（`xtsks.schema.json`）：

| 字段 | 类型 | 规则 | 当前状态 |
|---|---|---|---|
| `format_version` | integer | 当前为 `2`；读取方不认识的更高版本必须拒绝，不能猜 | 仅校验器识别 |
| `min_app_version` | integer | 低于此 versionCode 的 App 应拒绝导入 | **App 未读取** |
| `target_app_version` | integer | 包作者验证过的目标 versionCode；用于提示，不强制 | **App 未读取** |
| `compatibility.min_engine_version` | integer | 引擎最低版本 | 仅校验器识别 |
| `compatibility.max_engine_version` | integer | 引擎最高版本 | 仅校验器识别 |
| `compatibility.backward_compatible` | boolean | 是否声明向后兼容；不能替代实际读取测试 | 仅校验器识别 |
| `package_version` | semver | 包自身版本，格式 `x.y.z[-tag]` | 已校验 |

当前 App 的 `versionCode=19`。任何 `min_app_version > 19` 的包，在 App 接入读取逻辑前都不应被宣称为“可安装”。

## 3. 升级 / 回滚

- **升级**：先用 v1 包保证现有链路；v2 只在 `validate_xtsk.js` 和单元测试中生成，不替换 `presets.xtsks`。
- **回滚**：v2 包回滚 = 删除 `pkg` / `manifest.json`，回到 v1；不需要数据迁移，因为 App 从未消费 v2 字段。
- **签名**：`algorithm=none|sha256|ed25519` 只是结构位；未接证书、未做验签、未做 key 管理。正式分发前必须另行立项。
- **禁止**：把 `min_app_version` 写成 `1` 来“让旧 App 也能装”；这是谎报兼容性。

## 4. 兼容性测试状态

| 测试 | 状态 | 证据 |
|---|---|---|
| v1 单任务解析 | PASS | `check_presets` 5 个 `.xtsk`；`TaskImporter` 现有路径 |
| v1 bundle 解析 | PASS | `presets.xtsks` 5 任务；`validate_xtsk.js` legacy |
| v2 单任务结构 | PASS | `single-with-pkg.xtsk`，`validate_xtsk.js` |
| v2 bundle 结构 | PASS | `presets-v2.xtsks`，5 任务 + manifest 哈希 |
| v2 bundle App 导入 | **未测试/预期失败** | 当前实现不读 `manifest.json`；P2 接入后再补真机证据 |
| 签名验证 | **未实现** | 只有 schema 位 |
| 跨版本回滚 | **未测试** | 需要真机/模拟器安装旧包 |

## 5. 后续动作

1. P2 接 `.xtsks` v2 读取：识别 `manifest.json`、校验 `min_app_version`、跳过非任务 entry。
2. 补一条真实 v2 bundle 导入的 JVM/仪器测试；在未通过前，`contract_status` 保持 `PARTIAL`，不得写 `PASS`。
3. 兼容矩阵每次 App `versionCode` 变更时更新；旧行保留，不覆盖历史。
