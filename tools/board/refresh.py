#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""refresh.py — AutoTask 看板“一键更新”（离线、幂等、dry-run 友好）。

一条命令跑完：
  1. 复用 tools/board/collect_git_pulse.py 的函数重采 git 脉搏（离线，不 fetch）；
  2. 合并/刷新 docs/board-data/*.json 中“由底层事实派生”的字段：
       - pulse.json   整段由 collect_git_pulse 重采（保留 _provenance，补登记新叶子、清理失效指针）；
       - contract.json G3 绑定（design/final/contract/*.bindings.json）、G4 状态格
         （EVIDENCE/2026-12-08/g4-eval/g4-state.json）、任务图计数（workflow/ui-1to1-closeout-tasks.json）、
         TASK 卡计数（TASKS/TASK-*.md）；
       - governance.json drift_auto（本地 git 脏树/ahead-behind，离线）；
       - 五个 JSON 统一刷新 _inputs（输入文件 sha256）与 _refresh（generated_at/source_head/dirty 标记）；
     绝不重算人工审计分（surfaces 20/63、governance 56.4、chain 43.7 等），也绝不丢 _provenance。
  3. （2026-12-09 起）不生成 HTML：唯一 active 入口 prototype/board/PROJECT-BASELINE.html
     由 prototype/board/tools/refresh_board.py 重建（generate_baseline.py + board_gate.py）；
  4. 依次跑 validate_data.py --check、board_gate.py --check、check_core.py --json、check_governance.js；
  5. 打印 diff 摘要（哪些文件/业务数字变了、变了多少）。

head 语义（重要，见 docs/board-data/README.md 与归档的 docs/archive/board-20261208/REFRESH.md）：
  data JSON 顶层 `head` = 该文件业务数据“被测量/合并时”的 commit，允许落后于当前 HEAD；
  新鲜度不再看“等于/追上 HEAD”，而是看 `_inputs` 记录的输入文件 sha256 是否与磁盘一致。
  `_refresh.source_head` 仅记录本次刷新运行时的 HEAD（刷新动作发生的位置），不代表业务数据重新测量。

用法（仓库根目录）：
    python tools/board/refresh.py            # 真写：刷新 data + 跑全部门禁
    python tools/board/refresh.py --check     # dry-run/CI：只算不写；输入 digest/派生漂移或门禁红 -> exit 1

退出码：
    0  成功（--check 下表示无漂移且门禁全绿）；
    1  有漂移/STALE、任一校验红，或发生异常（输出会指明哪一步红、怎么修）。

约束：纯 stdlib；不 git add/commit/push；不删文件；不改 STATE/STATUS/HANDOFF/docs/00-canon；
      不手改 PROJECT-BASELINE.html；每个被改写的 data JSON 保持原 indent（pulse=2，其余=1）与 CRLF。
"""
from __future__ import annotations

import argparse
import copy
import hashlib
import importlib.util
import json
import re
import subprocess
import sys
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA_DIR = ROOT / "docs" / "board-data"
PULSE_COLLECTOR = Path(__file__).resolve().parent / "collect_git_pulse.py"

# 每个 data JSON 的缩进（现状：pulse=2，其余 4 个=1）。
FILE_INDENT = {
    "surfaces.json": 1,
    "contract.json": 1,
    "governance.json": 1,
    "chain.json": 1,
    "pulse.json": 2,
}
DATA_FILES = list(FILE_INDENT.keys())

# 每个 data JSON 的真实底层输入（glob 相对仓库根；刷新时展开为具体文件并记录 sha256）。
# 只放“该文件显示数字真正派生自”的稳定事实源；并发写入中的 WIP 目录（如 g4-states/）
# 在它成为 contract.g4_source 之前不纳入，避免刷新幂等被并发写入打断。
INPUT_SPECS = {
    "surfaces.json": [
        "design/final/autotask-ui-final-v2.html",
        "manifests/prototype-manifest.json",
    ],
    "contract.json": [
        "design/final/contract/*.contract.json",
        "design/final/contract/*.bindings.json",
        "design/final/contract/thresholds.json",
        "EVIDENCE/2026-12-08/g3-bindings/bindings-summary.json",
        # G4 当前源：2026-12-08 用 AVD 补测后的 19/450（g4-eval/ 为同日更早的 16/450 快照，标历史、不再作为当前源）
        "EVIDENCE/2026-12-08/g4-states/g4-state.json",
        "workflow/ui-1to1-closeout-tasks.json",
        "TASKS/TASK-*.md",
    ],
    "governance.json": [
        "workflow/metrics.json",
        "docs/governance/MEASUREMENT-RULES.md",
    ],
    "chain.json": [
        "EVIDENCE/2026-12-07/e2e-01/REPORT.md",
        "EVIDENCE/2026-12-07/8h-sprint/SCORECARD.md",
        "docs/governance/MEASUREMENT-RULES.md",
    ],
    "pulse.json": [
        "tools/board/collect_git_pulse.py",
    ],
}

# 业务 diff 忽略的元数据指针前缀（generated_at / _inputs / _refresh / _provenance 等）。
IGNORE_PREFIXES = (
    "/_refresh",
    "/_inputs",
    "/_provenance",
    "/generated_at",          # pulse 顶层采集时间
    "/window/generated_at",   # pulse window 内采集时间
)

# dirty/未提交快照属于“运行时工作树状态”，会被 refresh 自身写文件改变（一阶滞后），
# 验收口径明确“除 generated_at/dirty 外”，故不计入业务 diff（仍写入 data，供看板展示）。
DIRTY_IGNORE_PREFIXES = (
    "/dirty",                 # pulse 顶层 dirty 列表
    "/uncommitted",           # pulse 顶层 uncommitted 列表
    "/summary/uncommitted",   # pulse summary 中由 dirty 派生的计数/分类
    "/summary/dirty",
    "/drift_auto/dirty",      # governance drift_auto.dirty/dirty_count/dirty_paths
)

# contract 行合并备注的幂等标记（必须是连续子串，用于判断是否已合并过）。
MERGE_MARKER = "【refresh-merge】"

AUTO_PROV_SOURCE = (
    "tools/board/refresh.py 从底层事实自动派生（口径见 docs/board/REFRESH.md）"
)


# ---------------------------------------------------------------- 基础工具
def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def run_git(*args: str) -> str:
    r = subprocess.run(
        ["git", "-c", "core.quotePath=false", *args],
        cwd=ROOT, capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    if r.returncode != 0:
        raise RuntimeError(r.stderr.strip() or f"git {' '.join(args)} failed")
    return r.stdout.strip()


def git_info() -> dict:
    head = run_git("rev-parse", "--short", "HEAD")
    branch = run_git("rev-parse", "--abbrev-ref", "HEAD")
    status_raw = run_git("status", "--porcelain=v1")
    dirty_paths = [ln[3:].strip() for ln in status_raw.splitlines() if len(ln) >= 4]
    ahead = behind = None
    try:
        lr = run_git("rev-list", "--left-right", "--count", "origin/main...HEAD").split()
        if len(lr) == 2:
            behind, ahead = int(lr[0]), int(lr[1])
    except RuntimeError:
        pass  # 本地无 origin/main 引用时保持 None（离线、不 fetch）
    return {
        "head": head,
        "branch": branch,
        "dirty": bool(dirty_paths),
        "dirty_count": len(dirty_paths),
        "dirty_paths": dirty_paths,
        "ahead_of_origin": ahead,
        "behind_origin": behind,
    }


def load_json(path: Path):
    with path.open(encoding="utf-8") as f:
        return json.load(f)


def write_json_crlf(path: Path, obj, indent: int) -> None:
    """按原 indent 序列化并强制 CRLF、末尾换行；不写 BOM。"""
    text = json.dumps(obj, ensure_ascii=False, indent=indent)
    text = text.replace("\r\n", "\n").replace("\n", "\r\n")
    if not text.endswith("\r\n"):
        text += "\r\n"
    with path.open("w", encoding="utf-8", newline="") as f:
        f.write(text)


def expand_inputs(specs: list[str]) -> list[dict]:
    """把 glob 规格展开为具体存在的文件，返回 [{path(相对), sha256}]，按路径排序。"""
    entries = []
    seen = set()
    for spec in specs:
        matches = sorted(ROOT.glob(spec))
        for p in matches:
            if not p.is_file():
                continue
            rel = p.relative_to(ROOT).as_posix()
            if rel in seen:
                continue
            seen.add(rel)
            entries.append({"path": rel, "sha256": sha256_file(p)})
    entries.sort(key=lambda e: e["path"])
    return entries


def numeric_leaves(obj, prefix: str = "") -> dict:
    """与 validate_data.py 同口径：数值叶子（bool 算 int），排除顶层 _provenance/_inputs/_refresh。"""
    leaves = {}
    if isinstance(obj, dict):
        for key, value in obj.items():
            if prefix == "" and key in ("_provenance", "_inputs", "_refresh"):
                continue
            leaves.update(numeric_leaves(value, f"{prefix}/{key}"))
    elif isinstance(obj, list):
        for i, value in enumerate(obj):
            leaves.update(numeric_leaves(value, f"{prefix}/{i}"))
    elif isinstance(obj, bool) or isinstance(obj, (int, float)):
        leaves[prefix] = obj
    return leaves


def ensure_provenance(obj: dict, as_of: str, status: str, prune: bool = False) -> int:
    """为新增数值叶子补登记 _provenance；prune=True 时清理已不存在的陈旧指针（pulse 重采）。"""
    prov = obj.setdefault("_provenance", {})
    leaves = numeric_leaves(obj)
    added = 0
    for pointer in leaves:
        if pointer not in prov:
            prov[pointer] = {"source": AUTO_PROV_SOURCE, "as_of": as_of, "status": status}
            added += 1
    if prune:
        stale = [p for p in prov if p not in leaves]
        for p in stale:
            del prov[p]
    return added


# ---------------------------------------------------------------- pulse 重采
def collect_pulse_payload(git: dict, now_iso: str) -> dict:
    """复用 collect_git_pulse.py 的函数组装新鲜脉搏 payload（不写盘）。"""
    spec = importlib.util.spec_from_file_location("collect_git_pulse", PULSE_COLLECTOR)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)  # type: ignore[union-attr]

    repo = ROOT
    days = 7
    branches, current = mod.parse_branches(repo, "main")
    commits = mod.parse_commits(repo, days, mod.DEFAULT_MODULE_RULES)
    dirty = mod.parse_dirty(repo, mod.DEFAULT_MODULE_RULES)
    origin = mod.parse_origin(repo, "main", current)

    current_branch = next((b for b in branches if b["current"]), None)
    directions = mod.counts(c["direction"] for c in commits)
    for bucket in mod.DIRECTION_ORDER:
        directions.setdefault(bucket, 0)
    directions = {k: directions[k] for k in mod.DIRECTION_ORDER if k in directions}
    raw_prefixes = mod.counts(c["type"] or "(none)" for c in commits)
    other_prefixes = mod.counts(c["type"] or "(none)" for c in commits if c["direction"] == "其他")

    return {
        "generated_at": now_iso,
        "repo": repo.name,
        "window": {"days": days, "since_arg": f"{days} days ago", "generated_at": now_iso, "timezone": "UTC+8"},
        "window_days": days,
        "branch_current": current,
        "branches": branches,
        "commits": commits,
        "uncommitted": dirty,
        "dirty": dirty,
        "origin": origin,
        "summary": {
            "commits": len(commits),
            "branches": len(branches),
            "uncommitted": len(dirty),
            "dirty": len(dirty),
            "directions": directions,
            "raw_prefixes": raw_prefixes,
            "other_prefixes": other_prefixes,
            "modules": mod.counts(m for c in commits for m in c["modules"]),
            "daily": dict(sorted(mod.counts(c["date"] for c in commits).items())),
            "uncommitted_status": mod.counts(d["status"] for d in dirty),
            "uncommitted_staged": sum(1 for d in dirty if d["staged"]),
            "uncommitted_not_staged": sum(1 for d in dirty if not d["staged"]),
            "uncommitted_modules": mod.counts(d["module"] for d in dirty),
            "current_branch_vs_main": (
                {"branch": current, "ahead": current_branch["ahead"] if current_branch else None,
                 "behind": current_branch["behind"] if current_branch else None}
                if current_branch else None
            ),
        },
    }


# ---------------------------------------------------------------- contract 派生
def derive_contract(obj: dict, as_of: str) -> tuple[bool, list[str]]:
    """从绑定/G4/任务图/TASK 卡派生 contract.json 的机械字段。返回 (是否有业务变更, 说明)。"""
    notes = []
    changed = False
    totals = obj.setdefault("totals", {})
    rows = obj.setdefault("rows", [])
    row_by_id = {r.get("id"): r for r in rows}

    # 1) G3 绑定：直接读 design/final/contract/*.bindings.json（bind_anchors.py 同源事实）
    g3_routes = {}
    for bp in sorted((ROOT / "design/final/contract").glob("*.bindings.json")):
        b = load_json(bp)
        route = b.get("route") or bp.name.replace(".bindings.json", "")
        summ = b.get("summary") or {}
        anchors = b.get("anchors") or []
        classes = {}
        for a in anchors:
            cls = a.get("class") or "unknown"
            classes[cls] = classes.get(cls, 0) + 1
        g3_routes[route] = {
            "anchors": summ.get("anchors", len(anchors)),
            "bound": summ.get("bound", 0),
            "exempt": summ.get("exempt", 0),
            "unknown": summ.get("unknown", 0),
            "classes": classes,
            "source": f"design/final/contract/{bp.name}",
        }

    sum_anchors = sum(v["anchors"] for v in g3_routes.values())
    sum_bound = sum(v["bound"] for v in g3_routes.values())
    sum_exempt = sum(v["exempt"] for v in g3_routes.values())
    sum_unknown = sum(v["unknown"] for v in g3_routes.values())
    machine_contracts = len(g3_routes)

    for route, g in g3_routes.items():
        row = row_by_id.get(route)
        if row is None:
            notes.append(f"[contract] 警告：bindings 路由 {route} 在 rows 中无对应行，跳过行合并（请人工补行）")
            continue
        prev_g3 = row.get("g3") or {}
        # 已 BOUND 的行保留人工/既有 note（如 home/tasks 的口径说明）；仅新合并行用标准派生 note。
        if prev_g3.get("status") == "BOUND" and prev_g3.get("note"):
            g3_note = prev_g3["note"]
        else:
            g3_note = "exempt 与 unknown 均不计 bound；分母不缩；由 tools/board/refresh.py 从 *.bindings.json 派生"
        new_g3 = {
            "status": "BOUND" if g["unknown"] == 0 and (g["bound"] + g["exempt"]) == g["anchors"] else "PARTIAL",
            "anchors": g["anchors"],
            "bound": g["bound"],
            "exempt": g["exempt"],
            "unknown": g["unknown"],
            "classes": g["classes"],
            "source": g["source"],
            "checker": "python tools/ui-ir/bind_anchors.py --check",
            "note": g3_note,
        }
        if prev_g3 != new_g3:
            changed = True
        row["g3"] = new_g3
        if row.get("anchors") != g["anchors"]:
            row["anchors"] = g["anchors"]; changed = True
        if row.get("bound") != g["bound"]:
            row["bound"] = g["bound"]; changed = True
        gates = row.setdefault("gates", {})
        if gates.get("G3") is not True:
            gates["G3"] = True; changed = True
        # stage = 已通过的最后一关（G3 绑定已过、G4 未测）
        if gates.get("G4") is False and row.get("stage") in (None, "none", "G2", "G3"):
            if row.get("stage") != "G3":
                row["stage"] = "G3"; changed = True
        if route == "templates" and MERGE_MARKER not in (row.get("note") or ""):
            row["note"] = (
                (row.get("note") or "")
                + f"\n{MERGE_MARKER} {as_of} G3 已由 {g['source']} 机器绑定："
                f"{g['anchors']} 锚点 = {g['bound']} bound + {g['exempt']} exempt（unknown {g['unknown']}）；"
                "G1/G2 HTML 侧证据见 EVIDENCE/2026-12-08/templates-g1g2/（G1 四态 IR、G2 正式契约），"
                "G4/G5 未测、accepted 仍为 false；本 note 旧文为合并前历史描述，保留不改写。"
            )
            changed = True

    # totals（14 面矩阵行不变；machine_contracts 是“有机器契约的面数”，不是矩阵行数）
    g3_pass_rows = sum(1 for r in rows if (r.get("gates") or {}).get("G3"))
    for key, val in (
        ("anchors", sum_anchors), ("bound", sum_bound), ("exempt", sum_exempt),
        ("unknown", sum_unknown), ("G3", g3_pass_rows), ("machine_contracts", machine_contracts),
    ):
        if totals.get(key) != val:
            totals[key] = val; changed = True
    # surfaces 矩阵分母固定 14（14 个原型 section 行）；templates 本就是 row[4]，不新增第 15 行。
    if totals.get("surfaces") != len(rows):
        totals["surfaces"] = len(rows); changed = True

    # 2) G4 状态格：读当前源 g4-states/g4-state.json（2026-12-08 AVD 补测 19/450）
    g4_path = ROOT / "EVIDENCE/2026-12-08/g4-states/g4-state.json"
    if g4_path.is_file():
        g4 = load_json(g4_path)
        glob = g4.get("global") or {}
        if glob:
            cells = f"{glob.get('coverage_numerator')}/{glob.get('coverage_denominator')}"
            if totals.get("coverage_state_cells") != cells:
                totals["coverage_state_cells"] = cells; changed = True
            # 与账本既有 4 位小数精度对齐（16/450=0.0356），避免源文件 3 位小数造成无谓 diff。
            ratio = round(glob.get("coverage_numerator", 0) / glob.get("coverage_denominator", 1), 4)
            if totals.get("coverage_state_cells_ratio") != ratio:
                totals["coverage_state_cells_ratio"] = ratio; changed = True
            pr = [r.get("route") for r in g4.get("routes", []) if r.get("g4_pass")]
            if totals.get("g4_pass_routes") != pr:
                totals["g4_pass_routes"] = pr; changed = True
        for rt in g4.get("routes", []):
            row = row_by_id.get(rt.get("route"))
            if not row:
                continue
            g4row = row.setdefault("g4", {})
            mapping = {
                "numerator": rt.get("coverage_numerator"),
                "denominator": rt.get("coverage_denominator"),
                "coverage": rt.get("coverage"),
                "states_measured": rt.get("states_measured"),
                "states_total": rt.get("declared_states_total"),
                "g4_pass": rt.get("g4_pass"),
            }
            for k, v in mapping.items():
                if v is not None and g4row.get(k) != v:
                    g4row[k] = v; changed = True

    # 3) 任务图计数：workflow/ui-1to1-closeout-tasks.json（保留 by_gate/surface_task_map 等人工结构）
    tg_path = ROOT / "workflow/ui-1to1-closeout-tasks.json"
    if tg_path.is_file():
        tg = load_json(tg_path)
        tasks = tg.get("tasks") or []
        counts = {"total": len(tasks), "done": 0, "doing": 0, "todo": 0, "blocked": 0}
        for t in tasks:
            st = t.get("status")
            if st in counts:
                counts[st] += 1
        tg_obj = obj.setdefault("task_graph", {})
        for k, v in counts.items():
            if tg_obj.get(k) != v:
                tg_obj[k] = v; changed = True

    # 4) TASK 卡计数：TASKS/TASK-*.md（status 行 + checkbox），供看板 HTML 展示与模拟改动验证
    cards = []
    for tf in sorted((ROOT / "TASKS").glob("TASK-*.md")):
        text = tf.read_text(encoding="utf-8")
        m = re.search(r"状态[:：]\s*`?\s*(done|doing|todo|blocked)\b", text, re.IGNORECASE)
        status = m.group(1).lower() if m else "unknown"
        checked = len(re.findall(r"^\s*-\s*\[[xX]\]", text, re.MULTILINE))
        unchecked = len(re.findall(r"^\s*-\s*\[\s\]", text, re.MULTILINE))
        cards.append({"id": tf.stem.split("-")[0] + "-" + tf.stem.split("-")[1] if "-" in tf.stem else tf.stem,
                     "status": status, "checked": checked, "unchecked": unchecked,
                     "path": f"TASKS/{tf.name}"})
    tc = {
        "total": len(cards),
        "done": sum(1 for c in cards if c["status"] == "done"),
        "doing": sum(1 for c in cards if c["status"] == "doing"),
        "todo": sum(1 for c in cards if c["status"] == "todo"),
        "blocked": sum(1 for c in cards if c["status"] == "blocked"),
        "checked": sum(c["checked"] for c in cards),
        "unchecked": sum(c["unchecked"] for c in cards),
        "cards": cards,
        "source": "TASKS/TASK-*.md（tools/board/refresh.py 解析状态行与 checkbox）",
    }
    if obj.get("task_cards") != tc:
        obj["task_cards"] = tc; changed = True

    return changed, notes


# ---------------------------------------------------------------- governance 派生
def derive_governance(obj: dict, git: dict, as_of: str) -> bool:
    """离线派生 drift_auto（本地 git 状态）；保留人工 drift 叙述与 ci 远端块不动。"""
    drift_auto = {
        "generated_at": datetime.now().astimezone().isoformat(timespec="seconds"),
        "head": git["head"],
        "branch": git["branch"],
        "dirty": "true" if git["dirty"] else "false",
        "dirty_count": git["dirty_count"],
        "ahead_of_origin": git["ahead_of_origin"],
        "behind_origin": git["behind_origin"],
        "dirty_paths": git["dirty_paths"][:200],
        "note": "refresh.py 离线从本地 git 派生（不 fetch、不联网）；人工 drift 叙述与 ci 远端块保留不改。",
    }
    prev = obj.get("drift_auto")
    # generated_at 每次刷新都变，不计业务变更；其余字段比较
    prev_cmp = {k: v for k, v in (prev or {}).items() if k != "generated_at"}
    new_cmp = {k: v for k, v in drift_auto.items() if k != "generated_at"}
    obj["drift_auto"] = drift_auto
    return prev_cmp != new_cmp


# ---------------------------------------------------------------- 主流程
def build_new_objects(git: dict, now_iso: str, as_of: str, live: bool = True) -> tuple[dict, dict, list[str]]:
    """在内存中构建 5 个 JSON 的新对象（不写盘）。返回 {文件名: obj}, 旧对象快照, 说明。

    live=False（--check）：**不重采活快照**。pulse 与 governance.drift_auto 记录的是"最后一次刷新时"
    的 git 状态，HEAD 每提交一次就会变；若 check 时重算，防漂移门禁会每提交必红，变成"追 HEAD"。
    因此 check 只比对真正的底层输入（_inputs 的 sha256）与可复现派生（contract/g3/g4/task 计数），
    活快照由 refresh 真写时刷新（口径见 docs/board/REFRESH.md）。
    """
    old = {name: load_json(DATA_DIR / name) for name in DATA_FILES}
    new = copy.deepcopy(old)
    notes: list[str] = []

    # pulse：整段重采，保留 _provenance/_inputs/_refresh 由后续统一处理
    if live:
        pulse_payload = collect_pulse_payload(git, now_iso)
        old_pulse = new["pulse.json"]
        preserved_prov = old_pulse.get("_provenance")
        new_pulse = pulse_payload
        new_pulse["head"] = git["head"]
        if isinstance(preserved_prov, dict):
            new_pulse["_provenance"] = preserved_prov  # 先保留，ensure_provenance(prune) 再清理/补登
        new["pulse.json"] = new_pulse

    # contract / governance 派生
    c_changed, c_notes = derive_contract(new["contract.json"], as_of)
    notes.extend(c_notes)
    if live:
        g_changed = derive_governance(new["governance.json"], git, as_of)
    else:
        g_changed = False  # check 模式保留已记录的 drift_auto 活快照

    # 统一：_inputs + _refresh + provenance 补登记
    for name in DATA_FILES:
        obj = new[name]
        obj["_inputs"] = expand_inputs(INPUT_SPECS[name])
        obj["_refresh"] = {
            "generated_at": now_iso,
            "source_head": git["head"],
            "head": git["head"],
            "branch": git["branch"],
            "dirty": "true" if git["dirty"] else "false",
            "dirty_count": str(git["dirty_count"]),
            "tool": "tools/board/refresh.py",
            "note": "head=本次刷新运行时 HEAD（刷新动作位置）；顶层 head 为业务数据测量/合并时 commit，允许落后。",
        }
        status = "HISTORICAL" if name == "pulse.json" else "CURRENT"
        ensure_provenance(obj, as_of, status, prune=(name == "pulse.json"))

    # 顶层 head/as_of：仅当该文件业务派生内容确实变化时才推进到本次 HEAD/今天；
    # surfaces/chain 无自动派生字段，保持原 head/as_of（不假装重新测量）。
    if c_changed:
        new["contract.json"]["head"] = git["head"]
        new["contract.json"]["as_of"] = as_of
    if g_changed:
        new["governance.json"]["head"] = git["head"]
        new["governance.json"]["as_of"] = as_of
    # pulse 每次重采都带新 head/as_of（check 模式不重采，保留已记录快照）
    if live:
        new["pulse.json"]["head"] = git["head"]
        new["pulse.json"]["as_of"] = as_of

    return new, old, notes


def is_ignored(pointer: str, fname: str) -> bool:
    if any(pointer.startswith(p) for p in IGNORE_PREFIXES):
        return True
    if any(pointer.startswith(p) for p in DIRTY_IGNORE_PREFIXES):
        return True
    # 任意位置的 generated_at 都是刷新时间戳，不参与“业务 diff”幂等判定。
    if pointer.endswith("/generated_at"):
        return True
    return False


def diff_objects(old: dict, new: dict, fname: str) -> list[tuple[str, object, object]]:
    changes = []

    def walk(a, b, prefix=""):
        if isinstance(a, dict) and isinstance(b, dict):
            for k in sorted(set(a) | set(b)):
                walk(a.get(k, "<MISSING>"), b.get(k, "<MISSING>"), f"{prefix}/{k}")
        elif isinstance(a, list) and isinstance(b, list):
            if len(a) != len(b) and not is_ignored(prefix or "/", fname):
                changes.append((prefix or "/", f"list[{len(a)}]", f"list[{len(b)}]"))
            for i in range(min(len(a), len(b))):
                walk(a[i], b[i], f"{prefix}/{i}")
        else:
            if a != b and not is_ignored(prefix, fname):
                changes.append((prefix, a, b))

    walk(old, new)
    return changes


def print_diff_summary(old: dict, new: dict) -> int:
    total = 0
    print("\n=== diff 摘要（业务字段；generated_at/_inputs/_refresh/_provenance 已忽略）===")
    for name in DATA_FILES:
        changes = diff_objects(old[name], new[name], name)
        if not changes:
            print(f"  {name}: 无业务 diff")
            continue
        total += len(changes)
        print(f"  {name}: {len(changes)} 处业务变化")
        for pointer, a, b in changes[:25]:
            sa = str(a)[:60].replace("\n", " ")
            sb = str(b)[:60].replace("\n", " ")
            print(f"    {pointer}: {sa!r} -> {sb!r}")
        if len(changes) > 25:
            print(f"    ... 其余 {len(changes) - 25} 处略")
    print(f"  合计业务变化叶子：{total}")
    return total


def run_cmd(cmd: list[str], step: str, fix: str) -> bool:
    print(f"\n--- 门禁：{step} ---")
    r = subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True, encoding="utf-8", errors="replace")
    out = (r.stdout or "") + (r.stderr or "")
    # 打印关键尾部，避免刷屏；失败时打印全部
    if r.returncode == 0:
        tail = "\n".join(out.splitlines()[-6:])
        print(tail)
        print(f"[{step}] PASS (exit 0)")
        return True
    print(out)
    print(f"[{step}] FAIL (exit {r.returncode})")
    print(f"  怎么修：{fix}")
    return False


def run_gates() -> bool:
    ok = True
    ok &= run_cmd(
        [sys.executable, "tools/board/validate_data.py", "--check"],
        "validate_data.py --check（692 数值叶子 _provenance 覆盖）",
        "按输出补/修 docs/board-data/*.json 的顶层 _provenance（source/as_of/status），勿删既有登记；"
        "新增数值叶子必须登记，陈旧指针必须删除。",
    )
    ok &= run_cmd(
        [sys.executable, "prototype/board/tools/board_gate.py", "--check"],
        "board_gate.py --check（12 项：壳 SHA/manifest/契约/data/图/入口/URL/SHA/Not Ready）",
        "按 board_gate 输出的“怎么修”处理；HTML 只能由 prototype/board/tools/generate_baseline.py 生成，禁止手改。",
    )
    ok &= run_cmd(
        [sys.executable, "scripts/governance/check_core.py", "--json"],
        "check_core.py --json（V2.0-Core 治理）",
        "按 check_core 输出修复 STATE/STATUS/任务卡/证据等治理工件后再刷新看板。",
    )
    ok &= run_cmd(
        ["node", "tools/governance/check_governance.js"],
        "check_governance.js（治理文档/注册表/哈希）",
        "按 node tools/governance/check_governance.js 输出修复文档漂移/注册表/哈希。",
    )
    return ok


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="AutoTask 看板一键刷新（离线、幂等）")
    ap.add_argument("--check", action="store_true", help="dry-run/CI：只算不写；漂移或门禁红则 exit 1")
    args = ap.parse_args(argv)

    if not DATA_DIR.is_dir():
        print(f"[FATAL] 数据目录不存在：{DATA_DIR}")
        return 1

    git = git_info()
    now = datetime.now().astimezone()
    now_iso = now.isoformat(timespec="seconds")
    as_of = now.date().isoformat()
    print(f"[refresh] HEAD={git['head']} branch={git['branch']} dirty={git['dirty_count']} "
          f"ahead={git['ahead_of_origin']} behind={git['behind_origin']} mode={'CHECK' if args.check else 'WRITE'}")

    new, old, notes = build_new_objects(git, now_iso, as_of, live=not args.check)
    for n in notes:
        print(n)

    # 漂移判定（--check 与真写都先算 diff）
    business_total = print_diff_summary(old, new)

    # _inputs digest/集合漂移（CI 防漂移核心）
    input_drift = []
    for name in DATA_FILES:
        recorded = old[name].get("_inputs") or []
        fresh = new[name]["_inputs"]
        if recorded != fresh:
            input_drift.append(name)
    if input_drift:
        print(f"\n[STALE] _inputs 与磁盘不一致：{', '.join(input_drift)}")
        print("        输入文件已变化但 data JSON 未刷新；请运行：python tools/board/refresh.py")

    if args.check:
        if business_total > 0 or input_drift:
            print("\n[CHECK] 结果：DRIFT/STALE（未写盘）。运行 python tools/board/refresh.py 真写后再跑 --check。")
            return 1
        print("\n[CHECK] 无业务漂移、_inputs 一致；开始只读门禁…")
        if not run_gates():
            print("\n[CHECK] 门禁红：按上面“怎么修”处理后重跑。")
            return 1
        print("\n[CHECK] PASS：refresh --check exit 0。")
        return 0

    # 真写：先写 5 个 JSON（保持 indent/CRLF）
    for name in DATA_FILES:
        write_json_crlf(DATA_DIR / name, new[name], FILE_INDENT[name])
        print(f"[write] docs/board-data/{name} (indent={FILE_INDENT[name]}, CRLF)")

    # HTML 生成不在本脚本内：唯一 active 入口 prototype/board/PROJECT-BASELINE.html
    # 由 prototype/board/tools/refresh_board.py（generate_baseline.py + board_gate.py）负责。
    print("[skip] 本脚本只刷新 canonical 数据；HTML 由 prototype/board/tools/refresh_board.py 重建。")

    # 写后门禁
    if not run_gates():
        print("\n[FAIL] 写后门禁未全绿；按上面“怎么修”处理。data 已写，修复后重跑 refresh 即可。")
        return 1

    print("\n[DONE] refresh 完成：docs/board-data/*.json 已更新，validate/board_gate/check_core/check_governance 全绿。")
    print("       提示：本命令不做 git add/commit/push；提交前请人工复核 git diff。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
