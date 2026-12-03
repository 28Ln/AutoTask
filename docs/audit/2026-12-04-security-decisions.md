# 2026-12-04 安全决策记录（只记录，不改变行为）

本文件对应 `TASK-0002` P3。结论：**本轮不修改** `usesCleartextTraffic`、`allowBackup`、debug 签名；先把风险和收紧方案写清楚，避免“审计发现了但没人记得”。

## D1 `usesCleartextTraffic=true`

- 现状：`app/src/main/AndroidManifest.xml` 全局允许明文 HTTP。
- 为什么存在：默认 LLM endpoint 是 `http://127.0.0.1:11434/v1`；SignalHub 也是明文 HTTP，README 已注明“仅可信内网”。
- 风险：任意用户配置的 `http://` 远端 endpoint 都会明文发送截图/控件树/API key；同网段可被嗅探或中间人。
- 收紧方案（下个安全任务）：
  1. 新增 `network_security_config.xml`，默认 `cleartextTrafficPermitted="false"`；
  2. 仅对 `127.0.0.1`、`localhost`、`10.0.2.2` 开 cleartext；
  3. 远端 endpoint 强制 HTTPS，保存时校验 scheme；
  4. SignalHub 若需 LAN 使用，单独用 debug-only 配置或用户显式开关。
- 本轮不动的原因：会改变现有本地 Ollama / 局域网 SignalHub 的可用性，属于产品行为决策，需用户拍板。

## D2 `allowBackup=true` 且无 `dataExtractionRules`

- 现状：`AndroidManifest.xml` 的 `<application>` 没有 `allowBackup="false"`，也没有 `android:dataExtractionRules` / `fullBackupContent`。
- 风险：`adb backup` 或云备份可能带走任务文件、`runs.jsonl`、日志；虽然 LLM key 在 EncryptedSharedPreferences（Keystore 密钥通常不随备份走），但任务/日志仍是隐私数据。
- 收紧方案：
  1. `allowBackup="false"`；或
  2. 保留备份但加 `dataExtractionRules`，排除 `files/runs`、`files/logs`、`shared_prefs/global.xml`；
  3. 明确“换机迁移”是否依赖备份，再决定。
- 本轮不动的原因：可能影响用户换机/迁移路径，需产品确认。

## D3 release 可能仍用 debug 签名（D22）

- 现状：仓库没有 release keystore；`app/build.gradle` 的 release 构建配置未在本轮修改。
- 风险：若直接用 debug 签名出 release，无法上架/升级链不可信；但本轮没有发布动作。
- 收紧方案：发布前生成独立 release keystore，放 CI secret；`assembleRelease` 校验签名；在 `README` 写清“当前 debug APK 仅用于内部验证”。
- 本轮不动的原因：需要真实密钥/发布决策，属于 `AGENTS.md` 停止条件。

## 已落地的保护（本轮）

- LLM API key 与 signal token 均走 `EncryptedSharedPreferences`；旧 `global.llm_api_key` 读取时一次性迁移并删除。
- 日志文件、运行记录、诊断包统一经过 `LogSanitizer`：`Bearer`、`api_key`、`token`、`password`、`secret`、`sk-*` 掩码。
- 诊断包 `config/settings.json` 只输出 `llmApiKey:"***"` / `signalToken:"***"`，不输出明文。
- 崩溃文件从 `cacheDir/crash` 迁到 `filesDir/crash`，降低低存储时被系统先回收的概率。
