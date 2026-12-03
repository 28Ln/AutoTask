# P3 密钥/配置收口证据

## 已验证

1. `Preferences.llmApiKey` 写入后，`shared_prefs/global.xml` 为 `<map />`，无 `llm_api_key` 明文；见 `global-plain.txt`、`plain-key-check.txt`。
2. `shared_prefs/secure_global.xml` 只有 AndroidX Security 的 keyset 与加密后的键值，键名/值均不可读；见 `secure-prefs-head.txt`、`prefs-list.txt`。
3. `DeliveryAuditInstrumentedTest.llmKeyLivesOnlyInEncryptedPrefs` 在模拟器上断言：设置 `sk-instrumented-secret-123456` 后读回一致，`global.xml` 不含该串，`secure_global.xml` 存在。
4. `P3-diagnostics-key.zip` 是配置 key 后导出的诊断包：`meta.llmConfigured=true`，`config/settings.json.llmApiKey="***"`，zip 内所有条目均不含 `sk-test-secret` 明文。
5. `LogSanitizerTest` 覆盖 `Bearer` / `api_key` / `token` / `password` / `sk-*`。

## 未做/边界

- Keystore 不可用时当前实现**安全失败为空 key，不回退明文**；这比 RUN-PROMPT 的“退回 global”更严格，已在代码注释说明。若产品要求“失败仍可用”，需单独评估。
- `usesCleartextTraffic` / `allowBackup` / release 签名未改，只记录在 `docs/audit/2026-12-04-security-decisions.md`。
- 本证据来自 x86_64 模拟器，不是 arm64 真机。

## 复现

```powershell
adb shell am instrument -w -e class top.xjunz.tasker.core.diagnostics.DeliveryAuditInstrumentedTest top.xjunz.tasker.test/androidx.test.runner.AndroidJUnitRunner
adb shell run-as top.xjunz.tasker cat shared_prefs/global.xml
adb shell run-as top.xjunz.tasker cat shared_prefs/secure_global.xml
```
