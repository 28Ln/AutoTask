# -*- coding: utf-8 -*-
"""AutoTask 唯一 active 看板 · 一键刷新器（采集 → 刷 canonical → 重建 HTML → 门禁 → diff 摘要）。

链路（顺序固定，不反向调用归档旧板）：
  1. 采集 git 脉搏 + 刷新 canonical：委托 `tools/board/refresh.py`
     （它内部复用 `tools/board/collect_git_pulse.py`，只刷 docs/board-data/*.json，
      2026-12-09 起不再生成 HTML）。
  2. 重建 HTML：`prototype/board/tools/generate_baseline.py`
     （内存组装 profile/manifest/alignment/governance/chain/pulse 六键 → 写 sample → 注入壳）。
  3. 门禁：`prototype/board/tools/board_gate.py --check`（12 项，exit 0/1）。
  4. 打印 diff 摘要：refresh.py 已打印业务字段 diff；本脚本再给 HTML sha256 前后对比与步骤状态。

用法（仓库根或任意目录均可，脚本按自身位置定位 ROOT）：
  python prototype/board/tools/refresh_board.py          # 真写：refresh.py 写 canonical → 重建 HTML → 门禁
  python prototype/board/tools/refresh_board.py --check  # 只算不写：refresh.py --check + generate --check + gate --check

边界：
  - 不 commit/push；不发布；不删文件；
  - 不改 docs/board-data 数值（refresh.py 是唯一允许的派生刷新器，人工审计分只读）；
  - 不调用归档的 docs/archive/board-20261208/generate_baseline.py；
  - 任一步失败不中断后续步骤（容错），最后按门禁/生成/刷新退出码汇总 exit 1。
"""
from __future__ import annotations

import argparse
import hashlib
import subprocess
import sys
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
BOARD_DIR = TOOLS_DIR.parent
PROTOTYPE_DIR = BOARD_DIR.parent
ROOT = PROTOTYPE_DIR.parent

REFRESH_PY = ROOT / "tools" / "board" / "refresh.py"
GENERATE_PY = TOOLS_DIR / "generate_baseline.py"
GATE_PY = TOOLS_DIR / "board_gate.py"
OUT_HTML = BOARD_DIR / "PROJECT-BASELINE.html"


def sha256_file(path: Path) -> str | None:
    if not path.exists():
        return None
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest().upper()


def run_step(title: str, cmd: list[str], required: bool = True) -> int:
    """实时透传子进程输出；返回退出码。required=False 时失败只告警不阻断。"""
    print("\n" + "=" * 78)
    print(f"[STEP] {title}")
    print("       $ " + " ".join(cmd))
    print("=" * 78)
    try:
        rc = subprocess.run(cmd, cwd=ROOT).returncode
    except FileNotFoundError:
        print(f"[WARN] 命令不存在：{cmd[0]}（跳过该步）")
        return 0 if not required else 1
    if rc == 0:
        print(f"[OK] {title} exit 0")
    else:
        print(f"[{'FAIL' if required else 'WARN'}] {title} exit {rc}")
        if not required:
            print("       非阻断步骤失败，继续后续链路。")
    return rc


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="AutoTask 看板一键刷新（采集→canonical→HTML→门禁）")
    ap.add_argument("--check", action="store_true", help="只算不写：refresh/generate 均用 --check，门禁只读")
    args = ap.parse_args(argv)
    mode = "CHECK（只读，不写盘）" if args.check else "WRITE（刷新 canonical + 重建 HTML）"
    print(f"[refresh_board] ROOT={ROOT}")
    print(f"[refresh_board] 模式：{mode}")

    before_sha = sha256_file(OUT_HTML)
    print(f"[refresh_board] 刷新前 HTML sha256：{before_sha or '(不存在)'}")

    rc_refresh = rc_generate = rc_gate = 0

    # 1) 采集脉搏 + 刷 canonical（refresh.py 内部已含 collect_git_pulse 与自带门禁）
    if REFRESH_PY.exists():
        cmd = [sys.executable, str(REFRESH_PY)]
        if args.check:
            cmd.append("--check")
        # refresh 失败（如漂移/其自带门禁红）不阻断 HTML 重建与本脚本门禁
        rc_refresh = run_step("1/3 采集 git 脉搏 + 刷新 docs/board-data（tools/board/refresh.py）",
                               cmd, required=False)
    else:
        print(f"[WARN] 未找到 {REFRESH_PY}；跳过 canonical 刷新，直接重建 HTML。")

    # 2) 重建 HTML（--check 时只在内存构建，不写 sample/HTML）
    if GENERATE_PY.exists():
        cmd = [sys.executable, str(GENERATE_PY)]
        if args.check:
            cmd.append("--check")
        rc_generate = run_step("2/3 重建 PROJECT-BASELINE.html（generate_baseline.py）", cmd)
    else:
        print(f"[FAIL] 缺少生成器：{GENERATE_PY}")
        rc_generate = 1

    # 3) 门禁（始终 --check 只读）
    if GATE_PY.exists():
        rc_gate = run_step("3/3 看板门禁（board_gate.py --check，12 项）",
                           [sys.executable, str(GATE_PY), "--check"])
    else:
        print(f"[FAIL] 缺少门禁：{GATE_PY}")
        rc_gate = 1

    after_sha = sha256_file(OUT_HTML)
    print("\n" + "#" * 78)
    print("[refresh_board] diff 摘要")
    print(f"  HTML sha256 前：{before_sha or '(无)'}")
    print(f"  HTML sha256 后：{after_sha or '(无)'}")
    if before_sha and after_sha:
        print(f"  HTML 是否变化：{'是（已重建）' if before_sha != after_sha else '否（字节一致）'}")
    print(f"  步骤退出码：refresh={rc_refresh}  generate={rc_generate}  gate={rc_gate}")
    if rc_gate != 0:
        print("  结论：门禁未全绿（FAIL）。按 board_gate 输出的“怎么修”处理后重跑。")
    elif rc_generate != 0:
        print("  结论：HTML 生成失败。")
    elif rc_refresh != 0:
        print("  结论：HTML 与门禁通过，但 canonical 刷新步骤返回非 0（见上；可能是漂移/其自带门禁红）。")
    else:
        print("  结论：全链路通过。")
    print("#" * 78)

    # 门禁/生成失败必红；refresh 在 WRITE 模式失败也计入（CHECK 模式下 refresh --check 的漂移信号同样返回 1）
    return 1 if (rc_gate != 0 or rc_generate != 0 or rc_refresh != 0) else 0


if __name__ == "__main__":
    sys.exit(main())
