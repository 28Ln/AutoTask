# installer_signed 证据链报告（本地测试 keystore）

- as_of：2026-12-08（Asia/Shanghai）
- 仓库：`C:\Users\Administrator\Desktop\automation\repos\autotask`（分支 `main`）
- 执行环境：Windows + PowerShell 7.6.4；`JAVA_HOME=C:\Program Files\Zulu\zulu-17`；keytool（Zulu 17）；apksigner `E:\Program Files\Android\SDK\build-tools\35.0.0\apksigner.bat`（版本 0.9）；Gradle 8.13（构建日志）
- 证据目录：`EVIDENCE/2026-12-08/release-signing/`

---

## 0. 结论（唯一允许口径）

> **installer_signed 证据已具备（本地测试 keystore，非上架密钥）。**

依据 `docs/governance/MEASUREMENT-RULES.md` §6：release APK 已用**非 debug** keystore（本地测试 keystore `autotask-test`）签名，`apksigner verify` 通过（exit 0，v2 方案 true），证书 SHA-256 已入账 `certificate.json`；`debug.keystore` 未被用作 installer_signed 证据。

**`formal_release_ready` 仍为 `false`。** 本轮只证明"本地测试密钥签出的 release 包可被 apksigner 验证"，**不代表正式发布就绪**。仍缺：

1. **正式发布密钥**：当前为本地随机生成的测试 keystore（`~/.autotask-signing/autotask-test-release.jks`），不是上架/正式签名密钥，也未走密钥托管与轮换流程。
2. **release notes**：版本 `2.1.0-fusion`（versionCode 19）尚无面向发布的 release notes / 变更说明。
3. **回滚路径**：无已发布版本的回滚方案（旧包留存、灰度/渠道回退、签名密钥一致性预案）。
4. **P0 关闭**：本轮未进行 P0 缺陷验收与关闭确认。
5. **干净设备安装验证**：仅完成构建与 apksigner 静态验证，未在干净设备/模拟器上执行安装、启动与冒烟验证。

> 本报告不声称、也不得被解读为 formal_release_ready 成立。

---

## 1. 证据清单

| 文件 | 内容 |
|---|---|
| `REPORT.md` | 本报告 |
| `apksigner-verify.txt` | `apksigner verify --verbose --print-certs` 完整输出（含退出码、APK 路径/大小/SHA-256 头） |
| `certificate.json` | 证书 subject/issuer/有效期/SHA-256、v1/v2/v3 方案结果、APK 路径与 SHA-256、as_of、安全自检 |
| `apk-sha256.txt` | release APK 的 SHA-256 摘要 |
| `gradle-assembleRelease.log` | `:app:assembleRelease --offline` 完整构建日志（BUILD SUCCESSFUL） |
| `diff-build.gradle-and-gitignore.txt` | 本任务对 `app/build.gradle` 与 `.gitignore` 的最小 diff |
| `keystore-generation.txt` | `keytool -genkeypair` 输出（不含密码） |
| `keystore-cert-list.txt` | `keytool -list -v` 证书元数据（不含密码） |
| `test-release-cert.pem` | 由 keystore 导出的**公钥证书** PEM（无私钥，可公开） |

---

## 2. 步骤与结果

### 2.1 生成项目本地测试 release keystore（非上架密钥）

- 路径（仓库内、gitignored）：`~/.autotask-signing/autotask-test-release.jks`
  - 绝对路径：`C:\Users\Administrator\Desktop\automation\repos\autotask\~/.autotask-signing\autotask-test-release.jks`
- 参数：`keytool -genkeypair -storetype JKS -keyalg RSA -keysize 2048 -validity 3650 -alias autotask-test -dname "CN=AutoTask Test, OU=Local, O=AutoTask, C=CN"`
- 结果：keytool exit=0，keystore 2182 字节；证书有效期 `2026-12-08T15:05:08+08:00` → `2036-12-05T15:05:08+08:00`（3650 天），自签名。
- **密码管理**：32 位随机密码存放于 `~/.autotask-signing/autotask-test-release.password`（本地文件，**不入库**）。本报告、构建日志与证据文件均**不回显明文密码**；密码仅由本地 `~/.autotask-signing/` 管理。
- 忽略规则：`.gitignore:26` 新增 `~/.autotask-signing/`（keystore 另被既有 `.gitignore:23 *.jks` 覆盖）。`git check-ignore -v` 证明见 §4.2。

### 2.2 让 release 构建使用该 keystore（最小、可回滚改动）

设计原则：

- **新增独立 `signingConfigs.release`**：从 `local.properties`（已 gitignore）的 `releaseStoreFile/releaseStorePassword/releaseKeyAlias/releaseKeyPassword` 读取，其次读环境变量 `RELEASE_STORE_FILE/RELEASE_STORE_PASSWORD/RELEASE_KEY_ALIAS/RELEASE_KEY_PASSWORD`；四项齐全才配置。
- **读取不到则不签名并打印明确提示**：`storeFile` 保持 `null`，release 产物为 unsigned，**不让默认构建失败**。
- `buildTypes.release` 使用 `signingConfigs.release`；**不再回退 `signingConfigs.debug`**（debug.keystore 不能作为 installer_signed 证据）。
- **保留既有 `signingConfigs.xjunz` 与 `debug` buildType 不动**：debug 构建仍走原 `xjunz`（local.properties 既有 `storeFile=debug.keystore` 等键），避免影响并行的 debug/模拟器测量子任务。
- `local.properties`（gitignored，不入库）仅**追加** release 专用四键，既有 `sdk.dir/gpr.*/storeFile/...` 全部保留；密码由本地文件读入，未写入任何入库文件。

`app/build.gradle` 与 `.gitignore` 的 diff（完整原文另存于 `diff-build.gradle-and-gitignore.txt`）：

```diff
diff --git a/.gitignore b/.gitignore
index f001ee8..3a13ef1 100644
--- a/.gitignore
+++ b/.gitignore
@@ -23,6 +23,7 @@ local.properties
 *.jks
 *.keystore
 sign.properties
+~/.autotask-signing/
 
 # ---- 构建产物与日志 ----
 build_*.log
diff --git a/app/build.gradle b/app/build.gradle
index d91aa46..64aefb3 100644
--- a/app/build.gradle
+++ b/app/build.gradle
@@ -36,6 +36,27 @@ android {
                 keyPassword props['keyPassword']
             }
         }
+
+        // 本地测试 release 签名（installer_signed 证据链，非上架正式密钥）。
+        // 读取顺序：local.properties 的 releaseStoreFile/releaseStorePassword/releaseKeyAlias/releaseKeyPassword，
+        // 其次环境变量 RELEASE_STORE_FILE/RELEASE_STORE_PASSWORD/RELEASE_KEY_ALIAS/RELEASE_KEY_PASSWORD。
+        // 四项齐全才配置；缺失时 storeFile 保持 null，release 产物为 unsigned，并打印明确提示，不使默认构建失败。
+        release {
+            def releaseProps = loadLocalProperties()
+            def releaseStoreFile = releaseProps['releaseStoreFile'] ?: System.getenv('RELEASE_STORE_FILE')
+            def releaseStorePassword = releaseProps['releaseStorePassword'] ?: System.getenv('RELEASE_STORE_PASSWORD')
+            def releaseKeyAlias = releaseProps['releaseKeyAlias'] ?: System.getenv('RELEASE_KEY_ALIAS')
+            def releaseKeyPassword = releaseProps['releaseKeyPassword'] ?: System.getenv('RELEASE_KEY_PASSWORD')
+            if (releaseStoreFile && releaseStorePassword && releaseKeyAlias && releaseKeyPassword) {
+                storeFile rootProject.file(releaseStoreFile)
+                storePassword releaseStorePassword
+                keyAlias releaseKeyAlias
+                keyPassword releaseKeyPassword
+                println "[signing] release signing configured: storeFile=${releaseStoreFile}, keyAlias=${releaseKeyAlias} (password hidden)"
+            } else {
+                println "[signing] release signing NOT configured (need releaseStoreFile/releaseStorePassword/releaseKeyAlias/releaseKeyPassword in local.properties or RELEASE_* env); release APK will be UNSIGNED."
+            }
+        }
     }
     compileSdk compile_sdk_version
 
@@ -60,9 +81,10 @@ android {
             shrinkResources true
             minifyEnabled true
             proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
-            // 未配置签名时退回 debug 签名，保证克隆后 `assembleRelease` 也能出包
-            signingConfig signingConfigs.xjunz.storeFile != null
-                    ? signingConfigs.xjunz : signingConfigs.debug
+            // release 仅使用 signingConfigs.release（本地测试 release keystore）；
+            // 未配置时为 null → 产出 unsigned release 包，绝不回退 debug.keystore（debug 签名不算 installer_signed）。
+            signingConfig signingConfigs.release.storeFile != null
+                    ? signingConfigs.release : null
         }
         debug {
             debuggable true
```

> 回滚方式：`git checkout -- app/build.gradle .gitignore` 即可还原两处 tracked 改动；`~/.autotask-signing/` 与 `local.properties` 为本地未跟踪文件，删除即清理（不影响仓库）。

### 2.3 构建 release 测试包

命令：

```powershell
.\gradlew.bat :app:assembleRelease --offline --console=plain
```

结果：**BUILD SUCCESSFUL in 9m 6s**，`GRADLE_EXIT=0`；配置阶段打印 `[signing] release signing configured: storeFile=~/.autotask-signing/autotask-test-release.jks, keyAlias=autotask-test (password hidden)`，`:app:validateSigningRelease` 通过。完整日志见 `gradle-assembleRelease.log`。

产物：

- 路径：`app/build/outputs/apk/release/app-release.apk`
- 大小：**39,625,702 bytes（约 37.79 MiB）**
- SHA-256：**`3C6BACDFF172C78F4D52D5BF0379BE034E5380714A58CCEE742971BC161A2406`**（另存 `apk-sha256.txt`）
- 版本：versionCode 19 / versionName `2.1.0-fusion`（release 变体不追加 `-debug`）

### 2.4 apksigner verify 存证

命令：

```powershell
& "E:\Program Files\Android\SDK\build-tools\35.0.0\apksigner.bat" verify --verbose --print-certs `
  app\build\outputs\apk\release\app-release.apk
```

完整输出（原文见 `apksigner-verify.txt`，退出码 0）：

```text
Verifies
Verified using v1 scheme (JAR signing): false
Verified using v2 scheme (APK Signature Scheme v2): true
Verified using v3 scheme (APK Signature Scheme v3): false
Verified using v3.1 scheme (APK Signature Scheme v3.1): false
Verified using v4 scheme (APK Signature Scheme v4): false
Verified for SourceStamp: false
Number of signers: 1
Signer #1 certificate DN: CN=AutoTask Test, OU=Local, O=AutoTask, C=CN
Signer #1 certificate SHA-256 digest: e7b8ba0cf635718703cc0d1f59540bb7dba516a8cc2515aa94e45ebbb6f72ac6
Signer #1 certificate SHA-1 digest: d22028b35b3c3552f96751758fde44c937040ed7
Signer #1 certificate MD5 digest: 89666006905c3655aa65319b8eb6c21c
Signer #1 key algorithm: RSA
Signer #1 key size (bits): 2048
Signer #1 public key SHA-256 digest: 6a405a45e553050f06950535c42034d20aebb7d9cd2f713606ad4f29f138078b
Signer #1 public key SHA-1 digest: 9070645145cd915980cb15a9f68c10de7003c06a
Signer #1 public key MD5 digest: c36a5aa497847ebd20792d91504741f7
```

判定：

- `Verifies`，apksigner 退出码 **0**。
- **v2 方案 = true**，满足"v1/v2/v3 至少 v2 或 v3 通过"的验收要求。
- v1 = false 是当前 AGP 对该 minSdk/签名配置的默认方案选择（v2 已覆盖安装校验）；v3/v3.1/v4 未启用，不影响本次"非 debug keystore + verify 通过 + 证书入账"的 installer_signed 证据成立。

### 2.5 证书 SHA-256 入账（certificate.json）

`certificate.json` 关键字段（已用 `ConvertFrom-Json` 解析校验）：

| 字段 | 值 |
|---|---|
| subject | `CN=AutoTask Test, OU=Local, O=AutoTask, C=CN` |
| issuer | `CN=AutoTask Test, OU=Local, O=AutoTask, C=CN`（自签名） |
| 有效期 | `2026-12-08T15:05:08+08:00` → `2036-12-05T15:05:08+08:00`（3650 天） |
| 证书 SHA-256 | `E7B8BA0CF635718703CC0D1F59540BB7DBA516A8CC2515AA94E45EBBB6F72AC6` |
| 证书 SHA-1 | `D22028B35B3C3552F96751758FDE44C937040ED7` |
| 签名方案 | v1=false，**v2=true**，v3=false（v3.1/v4/SourceStamp=false） |
| APK | `app/build/outputs/apk/release/app-release.apk`，39,625,702 bytes，SHA-256 `3C6BACDFF172C78F4D52D5BF0379BE034E5380714A58CCEE742971BC161A2406` |
| as_of | `2026-12-08` |
| formal_release_ready | `false` |

交叉一致性：apksigner 输出的证书 SHA-256（小写 `e7b8ba0c…`）与 .NET 从导出 PEM 解析的 SHA-256（大写 `E7B8BA0C…`）完全一致；SHA-1 亦一致。

---

## 3. 安全自检

### 3.1 `git status --porcelain`（最终）

```text
 M .gitignore
 M app/build.gradle
 M docs/board/data/chain.json
 M docs/board/data/contract.json
 M docs/board/data/governance.json
 M docs/board/data/pulse.json
 M docs/board/data/surfaces.json
?? EVIDENCE/2026-12-08/g4-states/
?? EVIDENCE/2026-12-08/release-signing/
?? EVIDENCE/2026-12-08/templates-g1g2/
?? design/final/contract/templates.bindings.json
?? design/final/contract/templates.contract.json
?? tools/board/
```

- 本任务**只产生**两个 tracked 修改：`.gitignore`、`app/build.gradle`，以及未跟踪目录 `EVIDENCE/2026-12-08/release-signing/`。
- 其余 `docs/board/data/*`、`EVIDENCE/2026-12-08/g4-states/`、`templates-g1g2/`、`design/final/contract/*`、`tools/board/` 为**并行子 agent 同期产物**，本任务未触碰 `docs/board/` 任何文件。
- 针对密钥文件的过滤扫描（`.jks$|.keystore$|local\.properties`）结果：**无输出**，即 git status 中不出现任何 `.jks`/`.keystore`/`local.properties`。

### 3.2 `git check-ignore -v` 证明被忽略

```text
.gitignore:26:~/.autotask-signing/	~/.autotask-signing/autotask-test-release.jks
check-ignore jks exit=0
.gitignore:26:~/.autotask-signing/	~/.autotask-signing/autotask-test-release.password
check-ignore password exit=0
.gitignore:24:*.keystore	debug.keystore
root debug.keystore exit=0
.gitignore:24:*.keystore	app/debug.keystore
app debug.keystore exit=0
```

- 新测试 keystore 与密码文件均被 `.gitignore:26 ~/.autotask-signing/` 命中（exit 0）。
- 既有 `debug.keystore`（根目录与 `app/` 下）被 `.gitignore:24 *.keystore` 忽略，**未被本任务修改**，也未被用作 installer_signed 证据。

### 3.3 密码 / 私钥 / 提交安全

- 明文密码仅存在于本地 `~/.autotask-signing/autotask-test-release.password`（gitignored）；对 `EVIDENCE/2026-12-08/release-signing/` 全部文件及 `app/build.gradle`、`.gitignore` 做明文密码 `Select-String` 扫描：**0 命中**。
- 未执行任何 `git add` / `git commit` / `git push`；keystore、私钥、密码均未进入版本库。
- `test-release-cert.pem` 仅为**公钥证书**，不含私钥。
- 未修改 `debug.keystore`；未把 debug 签名包当作 installer_signed 证据。

### 3.4 边界遵守

- 未改 `app/src/main/`（无业务逻辑改动）；未碰 `docs/board/`、`STATE.json`、`STATUS.md`、`HANDOFF.md`、`docs/00-canon/`。
- 未删除/移动任何用户文件；未移动 `tools/`。
- 未杀并行子 agent 的 emulator / gradle 进程；构建使用 `--offline`，一次成功，未发生锁冲突重试。

---

## 4. 复现命令（PowerShell，仓库根目录）

```powershell
# 1) 生成测试 keystore（密码随机写入 ~/.autotask-signing/，不在终端回显）
New-Item -ItemType Directory -Force ~/.autotask-signing | Out-Null
$alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789'.ToCharArray
$pwd = -join (1..32 | ForEach-Object { $alphabet[(Get-Random -Maximum $alphabet.Length)] })
[IO.File]::WriteAllText("$PWD\~/.autotask-signing\autotask-test-release.password", $pwd)
keytool -genkeypair -v -keystore ~/.autotask-signing\autotask-test-release.jks -storetype JKS `
  -keyalg RSA -keysize 2048 -validity 3650 -alias autotask-test `
  -dname "CN=AutoTask Test, OU=Local, O=AutoTask, C=CN" -storepass $pwd -keypass $pwd

# 2) local.properties（gitignored）追加 release 专用键：
#    releaseStoreFile=~/.autotask-signing/autotask-test-release.jks
#    releaseStorePassword=<密码>
#    releaseKeyAlias=autotask-test
#    releaseKeyPassword=<密码>

# 3) 构建
.\gradlew.bat :app:assembleRelease --offline --console=plain

# 4) 验证
& "E:\Program Files\Android\SDK\build-tools\35.0.0\apksigner.bat" verify --verbose --print-certs `
  app\build\outputs\apk\release\app-release.apk

# 5) 忽略证明
git check-ignore -v ~/.autotask-signing/autotask-test-release.jks
git check-ignore -v ~/.autotask-signing/autotask-test-release.password
```

---

## 5. 未做 / 阻塞（formal_release_ready 仍为 false 的原因）

- 未使用正式上架密钥；测试 keystore 仅用于本地证据链。
- 未产出 release notes、未定义回滚路径、未关闭 P0、未做干净设备安装/启动验证。
- 按任务边界，本轮**未更新** `STATE.json` / `STATUS.md` / `HANDOFF.md` / `docs/00-canon/`；标志位入账与看板渲染由主流程/治理步骤决定。
- 证据文件目前为未跟踪状态（按要求未 `git add`）；后续如需入库，应由主流程在确认无密钥后统一 `git add EVIDENCE/2026-12-08/release-signing/`。
