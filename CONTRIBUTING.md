# 贡献指南

## 开发环境

| 项 | 版本 |
|---|---|
| JDK | 17 |
| Android SDK | API 36 |
| Gradle | 8.13（wrapper 自带，无需单独安装） |
| Node.js | 18+（仅生成/校验预置任务时需要） |

克隆后直接构建，**不需要** `local.properties`：

```bash
git clone <repo-url>
cd autotask
./gradlew :app:assembleDebug
```

只有需要自定义签名时才创建 `local.properties`：

```properties
sdk.dir=/path/to/Android/SDK
storeFile=my-release.jks
storePassword=****
keyAlias=****
keyPassword=****
```

## 提交前检查

三项全绿才算完成：

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :tasker-engine:test
node tools/check_presets.js app/src/main/assets/presets.xtsks
```

## 代码约定

### 注释

- 中文注释，说明**为什么**这么做，而不是复述代码在做什么
- 修 bug 时，若原因不显然，在注释里写明「原实现是什么、为什么错」，避免被后人改回去
- 引用审计编号时用 `审计 P0-x` / `审计 Nx` 格式，便于对照 `docs/archive/2026-11-audit/AUDIT_REPORT.md`；当前结论以 `docs/00-canon/` 为准

### Kotlin

- 4 空格缩进，遵循 `kotlin.code.style=official`
- 优先 `val`，优先不可变集合
- 跨线程共享的可变状态必须加锁或使用并发容器；`HashMap` + `@Synchronized` 优于裸 `HashMap`

### 信号链路

`app/src/main/java/top/xjunz/tasker/task/signal/SignalCore.kt` **禁止 import 任何 `android.*`**。
该文件的全部内容必须能在 JVM 单测中直接实例化——这是信号链路可测试性的前提。

新增信号相关逻辑时，先判断能否放进 `SignalCore.kt`；放得进去就必须配单测。

## 预置任务

`app/src/main/assets/presets.xtsks` 是**生成产物**，不要手改。

```bash
# 1. 改生成脚本
vim tools/build_presets.js

# 2. 重新生成
node tools/build_presets.js app/src/main/assets/presets.xtsks

# 3. 跑门禁
node tools/check_presets.js app/src/main/assets/presets.xtsks
```

### 门禁会拦截的坑

| 检查 | 拦的问题 |
|---|---|
| A | 手改 JSON 后忘记重算 checksum |
| B | 缺 `preloadFlow`，referent 从未注册 |
| C | `containsUiObject` 缺 `rfc[0]`，运行时抛异常 |
| D | `elseFlow` 的 relation 不是 `REL_OR`，`if` 失败时 `else` 被跳过 |
| E | `then`/`do` 的 relation 是 `REL_ANYWAY`，导入即报错 |
| F | `click` 引用了未声明的 referent |
| G | `do`/`then` 没有 `If`/`When` 前驱，**静默跳过但报成功** |

## 提 PR

1. 从 `main` 切分支
2. 保持单个 PR 的改动聚焦
3. PR 描述里写清：改了什么、为什么、怎么验证的
4. 涉及行为变更的，同步更新 `CHANGELOG.md`

## 报告问题

请附上：

- 设备型号与 Android 版本
- 执行模式（辅助功能 / Shizuku）
- 复现步骤
- `adb logcat -s TaskRuntime SignalHub ResidentTaskScheduler` 的相关片段
- 若涉及选择器失效：运行「BN-导出控件树」后的 `ui-tree.txt`

## License

提交的代码默认按 [Apache-2.0](LICENSE) 授权。
