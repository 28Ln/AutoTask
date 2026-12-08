# fresh clone（提交后）验证 — 2026-12-09

- 方式：`git clone --depth 1 --no-hardlinks file:///C:/Users/Administrator/Desktop/automation/repos/autotask %TEMP%\autotask-clone-20261209`
- clone HEAD：`c6d9ddb`（= origin/main，工作树 0 改动）
- `python prototype/board/tools/board_gate.py --check` → **PASS=12 / WARN=0 / INFO=0 / FAIL=0，exit 0**
- `python prototype/board/tools/generate_baseline.py --check` → exit 0（内存构建 157,121 B；与源 157,112 B 的 9 B 差异全部在 BOARD_DATA 内的 `generated_at` 与 `profile.repo_path`，gate check1 归一化时整段删除，不影响结构等值）

## 结论

提交后的普通 fresh clone 无需任何 overlay / patch，直接可跑门禁与生成器；唯一入口、唯一数据源、唯一 URL 三件事都能在该 clone 里复核。
