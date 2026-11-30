# 发布产物与推送结果（2026-11-30）

| 产物 | 路径 | bytes | SHA256 |
|---|---|---:|---|
| debug APK | app/build/outputs/apk/debug/app-debug.apk | 50351903 | 28E7CB5E106B224E9CC3EC0DA6E0D84D10B7B23119A21FB72D6B528691DC3CA4 |
| local bundle | docs/exports/AutoTask-main-2026-11-30.bundle | 37119615 | git bundle `d7e5211..main` (42 commits) |

## 推送

- `git push origin main --tags` -> `Permission denied to 28Ln`（非协作者）。
- origin = `ssh://git@ssh.github.com:443/xjunz/AutoTask.git`（SSH over 443，唯一可用传输；HTTPS 与 SSH:22 不通）。
- 需授权 28Ln 写权限后：`git push -u origin main --tags`；或从 bundle 恢复。

## 签名

- release 未配置正式签名 -> 回退 debug 签名，**不可正式上架**（DEV D22）。

## APK 不入库

- build/ 被 .gitignore 忽略；APK 只登记路径/字节/SHA256。bundle 37MB 不入库，登记路径与提交范围。
