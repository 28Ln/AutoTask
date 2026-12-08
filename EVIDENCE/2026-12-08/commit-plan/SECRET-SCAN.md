# SECRET-SCAN — 只读清账安全扫描（2026-12-08）

- 窗口：T1 11:13:37 → T4 11:30:14（+08:00）；HEAD `8c11463`；暂存区全程为 0。
- 范围：32 个 ` M` 的 diff 新增行 + 全部未跟踪文本文件（`git ls-files --others --exclude-standard`）；二进制按扩展名/体积检查。逐文件结论见 `inventory.json` 的 `safe/reason`。

## 1. 扫描模式（只读 Select-String / Get-FileHash / Get-ChildItem）

1. 私钥 `BEGIN [A-Z ]*PRIVATE KEY`；2. AWS `AKIA[0-9A-Z]{16}`；3. OpenAI `sk-[A-Za-z0-9]{20,}`；4. GitHub `ghp_[A-Za-z0-9]{36}`；5. `(?i)bearer\s+[A-Za-z0-9\-\._~\+/=]{8,}`；6. 密钥赋值 `(?i)(token|api[_-]?key|secret|password|passwd|pwd)\s*[:=]\s*["'][^"']{6,}`；7. Windows 本机路径 `[A-Za-z]:\\Users\\`、`file:///[A-Za-z]:/Users/`；8. Nix 路径 `/(home|Users)/...`；9. 邮箱/手机号/身份证正则；10. 真机序列号 `RPT[0-9A-Z]{10,}`；11. 禁入路径 `build/`、`captures/`、`*.jks/*.keystore/*.apk/*.aab/*.dex/*.class/*.hprof/*.jar`、`local.properties`、`sign.properties`；12. 大文件 >2MB 与二进制扩展名清单。

## 2. 命中与未命中

- **硬命中（私钥/AKIA/sk-/ghp_/Bearer/密钥赋值/禁入路径/>2MB）：0。**
- `local.properties`、`debug.keystore` 在磁盘上但被 `.gitignore` 忽略、未跟踪，不在改动集。
- 二进制 59 个（57 PNG + 2 MP4），最大 713,754 B（`EVIDENCE/2026-12-07/e2e-01/{run,16-run}.mp4`），均 <2MB；无 apk/aab/jks。
- 卫生项（非密钥；私有仓可接受，公开前需脱敏）：
  - 本机绝对路径 `file:///C:/Users/Administrator/...`：17 个证据 JSON 的 `source` 字段，外加 `EVIDENCE/2026-12-06/fresh-audit/REPORT.md`、`docs/board/README.md`（`C:\Users\...` 命令示例）。
  - 真机序列号 `RPT0220428003767`：`STATE.json`、`HANDOFF.md`、`docs/00-canon/TRUTH.md`、`docs/governance/AI-HANDOFF.md`、`docs/exports/AutoTask-progress-2026-12-02.csv`、`EVIDENCE/2026-12-06/fresh-audit/{REPORT,30-DAY-PLAN}.md`、`docs/board/AUTOTASK-BASELINE.html`、`docs/board/data/{chain,contract,governance}.json`。
  - 邮箱正则命中均为 `ssh://git@ssh.github.com:443/28Ln/AutoTask.git`（git 远端 URL，非邮箱、非密钥）。
- 重复文件（SHA256 相同，非安全问题，备查）：`16-run.mp4`≡`run.mp4`（`743EE29949E3290D…`）；`android-tasks-empty-0tasks.xml`≡`android-tasks-restored.xml`（`C8A779F123BA9239…`）。

## 3. 侦察期间漂移（其它进程写入，非本侦察）

- 11:21–11:27 新增 G3/G4 工作流文件 10 个（inventory 中主题 `drift-2026-12-08-g3g4`）：`EVIDENCE/2026-12-08/g3-bindings/{REPORT.md,bindings-summary.json}`、`EVIDENCE/2026-12-08/g4-eval/{SUMMARY.md,g4-state.json}`、`design/final/contract/{thresholds.json,home.bindings.json,tasks.bindings.json,anchor-binding.schema.json}`、`tools/ui-ir/{bind_anchors.py,g4_eval.py}`；`design/final/contract/RULER.md`、`docs/board/data/governance.json` 时间戳更新（字节数未变）。扫描无硬命中；是否入库待负责人确认。

## 4. 结论

- 改动集**无禁止入库的密钥/证书/构建产物/大二进制**；卫生项为证据原文中的本机路径与设备序列号，私有远端（28Ln/AutoTask）可随证据入库，若未来公开须先脱敏（路径相对化、序列号占位化）。
- 本侦察未执行任何 git 写操作；仅写入本文件、`inventory.json` 与 `docs/governance/COMMIT-PLAN.md`。
