# -*- coding: utf-8 -*-
"""AutoTask 唯一 active 看板 · 基线生成器（QT 模板壳适配版）。

职责（只做组装，不复制数字、不写第二套数值 JSON）：
  1. 只读 docs/board-data/*.json（canonical，由 tools/board/refresh.py 派生）；
  2. 可选读 prototype/board/data/source-registry.json（由 A 维护；缺失时用本文件内置映射）；
  3. 在内存里把 canonical 五本账组装成壳需要的六键 BOARD_DATA：
       profile / manifest / alignment / governance / chain / pulse；
  4. 把组装结果写一份 prototype/board/data/board-data.sample.json（build_artifact=true，
     供 A 建 registry 与 board_gate.py 校验覆盖率用）；
  5. 把 BOARD_DATA 注入壳 PROJECT-BASELINE.template.html 的唯一占位符
     `window.BOARD_DATA = __BOARD_DATA__;`，输出 PROJECT-BASELINE.html；
     除占位符替换外，其他字节与壳模板完全一致。

用法：
  python prototype/board/tools/generate_baseline.py            # 写 sample + HTML
  python prototype/board/tools/generate_baseline.py --check    # 只在内存构建，不写盘；exit 0/1

边界：不 commit/push；不发布；不改 docs/board-data 数值；不写 source-registry.json。
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from datetime import datetime
from pathlib import Path

# ---------------------------------------------------------------------------
# 路径
# ---------------------------------------------------------------------------
TOOLS_DIR = Path(__file__).resolve().parent
BOARD_DIR = TOOLS_DIR.parent                      # prototype/board
PROTOTYPE_DIR = BOARD_DIR.parent                  # prototype
ROOT = PROTOTYPE_DIR.parent                       # 仓库根 autotask
CANON_DIR = ROOT / "docs" / "board-data"
SHELL_PATH = BOARD_DIR / "PROJECT-BASELINE.template.html"
OUT_HTML = BOARD_DIR / "PROJECT-BASELINE.html"
DATA_DIR = BOARD_DIR / "data"
SAMPLE_PATH = DATA_DIR / "board-data.sample.json"
REGISTRY_PATH = DATA_DIR / "source-registry.json"
ASSETS_DIR = BOARD_DIR / "assets" / "prototypes"

CANON_FILES = ["surfaces.json", "contract.json", "governance.json", "chain.json", "pulse.json"]
SIX_KEYS = ["profile", "manifest", "alignment", "governance", "chain", "pulse"]

# 展示层固定标签（不是数值；数值一律来自 canonical）
GATE_NAMES = {"G1": "测量", "G2": "契约", "G3": "绑定", "G4": "几何", "G5": "验收"}
STATUS_CLASS_LABEL = {"measured": "已测量", "no_prototype": "无原型", "deprecated": "已废弃"}
CHIP_CLASS = {"measured": "ok", "no_prototype": "missing", "deprecated": "blocked"}


# ---------------------------------------------------------------------------
# 小工具
# ---------------------------------------------------------------------------
def load_json(path: Path):
    with path.open("r", encoding="utf-8") as f:
        return json.load(f)


def project_name_from_project_md() -> str:
    """从 PROJECT.md 第一个一级标题取项目名；取不到回退 AutoTask（仅名字，不是数值）。"""
    pm = ROOT / "PROJECT.md"
    if pm.exists():
        for line in pm.read_text(encoding="utf-8").splitlines():
            m = re.match(r"^#\s+(.+?)\s*$", line)
            if m:
                return m.group(1).strip()
    return "AutoTask"


def project_summary_from_project_md() -> str:
    pm = ROOT / "PROJECT.md"
    if not pm.exists():
        return ""
    lines = pm.read_text(encoding="utf-8").splitlines()
    buf = []
    started = False
    for line in lines:
        if re.match(r"^#\s+", line):
            started = True
            continue
        if started:
            if line.strip().startswith("##"):
                break
            if line.strip():
                buf.append(line.strip())
        if len(" ".join(buf)) > 240:
            break
    return " ".join(buf)[:240]


# 4 个 measured 但 canonical screenshot 为空的 sheet：已用 Playwright 从唯一原型源
# design/final/autotask-ui-final-v2.html 真实截取（见 EVIDENCE/2026-12-09/shell/sheet-captures.json）。
# 截图落 assets/prototypes/sheet-<id>.png；若磁盘缺图则走 NO CAPTURE 显式兜底（不伪造、不拿别的图顶替）。
SHEET_CAPTURE_IDS = {
    "sheet-pack-detail",
    "sheet-task-more",
    "sheet-delete-confirm",
    "sheet-signal-test",
}


def thumb_map() -> dict:
    """本地 PNG → 按 surface id 映射板内相对路径；PNG 只是缩略图，不是原型源。
    兼容两种命名：01-home-dark.png（取 home）与 sheet-pack-detail.png（取整个 stem）。"""
    mapping = {}
    if not ASSETS_DIR.exists():
        return mapping
    for p in sorted(ASSETS_DIR.glob("*.png")):
        m = re.match(r"^\d+-(.+)-dark$", p.stem)
        key = m.group(1) if m else p.stem
        mapping[key] = f"assets/prototypes/{p.name}"
    return mapping


def sheet_capture_override(sid: str, thumb):
    """对 4 个已知 sheet 返回 (screenshot 仓库相对路径或 'NO CAPTURE', capture_status)。
    截到图：thumb 已由 thumb_map 解析为 assets/prototypes/sheet-*.png；
    缺图：显式 NO CAPTURE（页面显示“NO CAPTURE（measured，无原型截图）”，gate 降 WARN）。"""
    if sid not in SHEET_CAPTURE_IDS:
        return None, None
    if thumb and str(thumb).startswith("assets/prototypes/sheet-"):
        return f"prototype/board/{thumb}", "captured"
    return "NO CAPTURE", "no_capture"


def derive_state(score) -> str:
    try:
        s = float(score)
    except (TypeError, ValueError):
        return "未测"
    if s >= 80:
        return "强"
    if s >= 50:
        return "部分"
    return "弱"


def count_uncommitted(items: list) -> dict:
    modified = deleted = untracked = 0
    names = []
    for it in items or []:
        if not isinstance(it, dict):
            continue
        xy = str(it.get("xy") or it.get("status") or "")
        st = str(it.get("status") or xy[:1] or "")
        path = it.get("path") or ""
        if st.startswith("M") or xy.startswith("M"):
            modified += 1
        elif st.startswith("D") or xy.startswith("D"):
            deleted += 1
        elif st.startswith("?") or xy.startswith("?"):
            untracked += 1
        if path and len(names) < 10:
            names.append(path)
    return {
        "modified": modified,
        "deleted": deleted,
        "untracked": untracked,
        "names": "；".join(names),
    }


def gap_names(gaps: dict) -> list:
    out = []
    for item in (gaps or {}).get("no_prototype", []) or []:
        if isinstance(item, str):
            out.append(item)
        elif isinstance(item, dict):
            out.append(item.get("id") or item.get("name") or "")
    return [x for x in out if x]


# ---------------------------------------------------------------------------
# 六键组装
# ---------------------------------------------------------------------------
def build_profile(surfaces: dict, contract: dict, governance: dict, chain: dict,
                  pulse: dict, project_name: str, generated_at: str) -> dict:
    den = surfaces.get("denominator", {})
    by_state = den.get("by_state", {})
    by_kind = den.get("by_kind", {})
    total = den.get("total")
    measured = by_state.get("measured")
    no_proto = by_state.get("no_prototype")
    deprecated = by_state.get("deprecated")
    ct_totals = contract.get("totals", {})
    gov_comp = governance.get("composite", {})
    chain_total = chain.get("total", {})
    gov_flags = governance.get("flags", {})

    proto_pages = sum(
        1 for s in surfaces.get("surfaces", [])
        if s.get("kind") == "page" and s.get("prototype_exists") and s.get("status_class") == "measured"
    )

    dimensions = [
        {
            "key": "surface_coverage",
            "name": "面覆盖（已测量）",
            "score": measured,
            "display": f"{measured}/{total}",
            "unit": " 面 · 已测量",
            "note": f"surfaces.denominator：measured {measured} / total {total}；no_prototype {no_proto}、deprecated {deprecated}",
        },
        {
            "key": "contract_coverage",
            "name": "契约覆盖（G1–G5 有面）",
            "score": ct_totals.get("surfaces"),
            "display": f"{ct_totals.get('surfaces')}/{total}",
            "unit": " 面 · 入契约账",
            "note": (
                f"contract.totals.surfaces={ct_totals.get('surfaces')}；"
                f"G1={ct_totals.get('G1')} G2={ct_totals.get('G2')} G3={ct_totals.get('G3')} "
                f"G4={ct_totals.get('G4')} G5={ct_totals.get('G5')}；accepted={ct_totals.get('accepted')}"
            ),
        },
        {
            "key": "governance",
            "name": "治理复合分",
            "score": gov_comp.get("score"),
            "display": str(gov_comp.get("score")),
            "unit": " 分 · 审计复合",
            "note": gov_comp.get("formula") or "governance.composite",
        },
        {
            "key": "chain",
            "name": "全链路加权分",
            "score": chain_total.get("score"),
            "display": str(chain_total.get("score")),
            "unit": " 分 · 7 段加权",
            "note": chain_total.get("formula") or "chain.total",
        },
        {
            "key": "weighted_proto",
            "name": "加权 / 原型分",
            "score": None,
            "display": "NOT MEASURED",
            "unit": "",
            "note": f"accepted={ct_totals.get('accepted')}、G5={ct_totals.get('G5')}；无加权总分，原型对照分未测量（原型页 {proto_pages} 个，1:1 未达标）",
        },
    ]

    return {
        "schema": "autotask-board-data/profile/v1",
        "generated_at": generated_at,
        "project": {
            "name": project_name,
            "summary": project_summary_from_project_md(),
            "what_it_is": "Android 重复点按的任务包定义、触发、可审计执行；本看板是只读快照。",
            "what_it_is_not": "本看板不是发布入口，也不产生 accepted；accepted 只能由 G5 产生。",
        },
        "repo_path": str(ROOT),
        "baseline": {
            "frozen_at": None,
            "note": "无独立冻结基线；canonical 只读快照，各文件 as_of 见 docs/board-data 与本 JSON 顶层。",
        },
        "scores": {
            "total": None,
            "target": 100,
            "shippable": bool(gov_flags.get("formal_release_ready")),
            "gate": {
                "id": "NOT-READY",
                "name": "accepted=0",
                "passed": False,
                "p0_failed": len(governance.get("blockers", []) or []),
            },
            "dimensions": dimensions,
            "evidence_structure": (
                f"accepted={ct_totals.get('accepted')}、G5={ct_totals.get('G5')}；"
                "加权总分与原型分 NOT MEASURED；治理/链路分为审计打分，不等于可交付。"
            ),
            "source": "docs/board-data/{surfaces,contract,governance,chain,pulse}.json",
        },
        "source_files": [f"docs/board-data/{n}" for n in CANON_FILES],
    }


def build_manifest(surfaces: dict, generated_at: str, thumbs: dict) -> dict:
    den = surfaces.get("denominator", {})
    by_kind = den.get("by_kind", {})
    by_state = den.get("by_state", {})
    total = den.get("total")
    measured = by_state.get("measured")
    no_proto = by_state.get("no_prototype")
    deprecated = by_state.get("deprecated")
    canonical_variant = surfaces.get("canonical_variant", {})
    gaps = surfaces.get("gaps", {})
    gap_ids = gap_names(gaps)
    gap_preview = "、".join(gap_ids[:8]) if gap_ids else "（gaps.no_prototype 为空）"

    apps = []
    for s in surfaces.get("surfaces", []):
        sc = s.get("status_class")
        sid = s.get("id")
        shot = s.get("screenshot")
        if not shot and sc in ("no_prototype", "deprecated"):
            shot = "NO PROTOTYPE"
        thumb = thumbs.get(sid) if s.get("prototype_exists") else None
        # 4 个 measured sheet：优先用 Playwright 真实截取的本地图；缺图显式 NO CAPTURE
        cap_shot, cap_status = sheet_capture_override(sid, thumb)
        if cap_shot:
            shot = cap_shot
        apps.append({
            "key": sid,
            "title": s.get("name"),
            "kind": s.get("kind"),
            "proto_path": s.get("prototype_ref") or "",
            "proto_exists": bool(s.get("prototype_exists")),
            "status": STATUS_CLASS_LABEL.get(sc, sc or "未测"),
            "status_class": CHIP_CLASS.get(sc, "blocked"),
            "note": s.get("note") or "",
            "entry": s.get("production_entry") or "",
            "thumb": thumb,
            "screenshot": shot,
            "capture_status": cap_status,
            "evidence": s.get("evidence", []) or [],
            "accepted": bool(s.get("accepted")),
            "stage": s.get("stage"),
        })

    return {
        "schema": "autotask-board-data/manifest/v1",
        "generated_at": generated_at,
        "canonical": {
            "path": canonical_variant.get("file", "design/final/autotask-ui-final-v2.html"),
            "note": canonical_variant.get("why", ""),
        },
        "spec_counts": {
            "gui": sum(1 for s in surfaces.get("surfaces", [])
                       if s.get("kind") == "page" and s.get("prototype_exists") and s.get("status_class") == "measured"),
            "pages": by_kind.get("page"),
            "dialogs": by_kind.get("dialog"),
            "sheets": by_kind.get("sheet"),
            "system": by_kind.get("system"),
            "login": by_kind.get("login"),
            "source": "surfaces.denominator.by_kind",
        },
        "apps": apps,
        "contract_baseline": {
            "path": "design/final/contract/*.contract.json",
            "entries": 0,
            "hash_match": 0,
            "hash_mismatch": 0,
            "missing": 0,
            "missing_files": [],
            "note": "本板不做旧壳式文件哈希基线；契约账见 alignment（contract.json）。",
        },
        "count_conflict": {
            "claim": surfaces.get("denominator_source", "")[:400],
            "reality": canonical_variant.get("file", ""),
            "verdict": "唯一原型源=" + str(canonical_variant.get("file", "")) +
                       "；assets/prototypes/*.png 仅为本地缩略图，不能当原型源。",
        },
        "not_measured": (total - measured) if (total is not None and measured is not None) else None,
        "no_prototype": no_proto,
        "deprecated": deprecated,
        "gap_summary": (
            f"{no_proto} 面无原型（status_class=no_prototype），{deprecated} 面废弃；"
            f"无原型面示例：{gap_preview}；完整清单以 surfaces.json#gaps.no_prototype 为准。"
        ),
        "dead_links": [],
        "history_note": surfaces.get("head_note", ""),
    }


def build_alignment(contract: dict, generated_at: str) -> dict:
    totals = contract.get("totals", {})
    rows = contract.get("rows", [])
    gate_def = contract.get("gate_definition", {})
    stages = []
    for g in ["G1", "G2", "G3", "G4", "G5"]:
        stages.append({
            "id": g,
            "name": GATE_NAMES.get(g, g),
            "rule": gate_def.get(g, ""),
        })

    g4_routes = []
    g4_source = contract.get("g4_source", "")
    # g4-state 源文件若存在，读 routes 汇总（只读）
    g4_state_path = ROOT / g4_source
    if g4_state_path.exists():
        try:
            g4_state = load_json(g4_state_path)
            for r in g4_state.get("routes", []):
                g4_routes.append({
                    "route": r.get("route"),
                    "numerator": r.get("coverage_numerator"),
                    "denominator": r.get("coverage_denominator"),
                    "anchors_total": r.get("anchors_total"),
                })
        except Exception:
            g4_routes = []

    max_delta = None
    for r in rows:
        d = (r.get("geometry") or {}).get("max_delta_dp")
        if isinstance(d, (int, float)):
            max_delta = d if max_delta is None else max(max_delta, d)

    bindings = []
    bdir = ROOT / "design" / "final" / "contract"
    if bdir.exists():
        bindings = sorted(f"design/final/contract/{p.name}" for p in bdir.glob("*.bindings.json"))

    next_batch = [
        {"id": b.get("id"), "why": b.get("why", "")}
        for b in contract.get("next_batch", []) or []
    ]
    blockers = [
        {"id": b.get("id"), "detail": b.get("detail", ""), "needs": b.get("needs", "")}
        for b in contract.get("blockers", []) or []
    ]

    return {
        "schema": "autotask-board-data/alignment/v1",
        "generated_at": generated_at,
        "stages": stages,
        "summary": {
            "surfaces": totals.get("surfaces"),
            "groups": 0,
            "blocked": sum(1 for r in rows if not r.get("accepted")),
            "accepted": totals.get("accepted"),
            "surfaces_at_g1": totals.get("G1"),
            "surfaces_at_g2": totals.get("G2"),
            "surfaces_at_g3": totals.get("G3"),
            "surfaces_at_g4": totals.get("G4"),
            "surfaces_at_g5": totals.get("G5"),
            "anchors_total": totals.get("anchors"),
            "anchors_bound": totals.get("bound"),
            "anchors_exempt": totals.get("exempt"),
            "anchors_measured": totals.get("bound"),
            "anchor_coverage": (
                round(totals["bound"] / totals["anchors"], 4)
                if totals.get("anchors") else None
            ),
            "state_cells": totals.get("coverage_state_cells"),
            "state_cells_ratio": totals.get("coverage_state_cells_ratio"),
            "max_delta": max_delta,
        },
        "groups": [],
        "matrix_surfaces": [],
        "matrix_states": [],
        "matrix_viewports": [],
        "matrix_state_labels": {},
        "matrix_title": "状态点阵（canonical 未提供 surface×state×viewport 分组）",
        "anchor_summary": {
            "file": contract.get("bindings_source", "design/final/contract/*.bindings.json"),
            "measure": g4_source,
            "total": totals.get("anchors"),
            "measured": totals.get("bound"),
            "unbound": max(0, (totals.get("anchors") or 0) - (totals.get("bound") or 0) - (totals.get("exempt") or 0)),
            "max_delta": max_delta,
            "surfaces": {},
        },
        "geometry": {
            "final_geometry_1366": "NOT MEASURED（无同画布 1366 几何快照）",
            "measure_master_test": g4_source,
            "measure_note": totals.get("coverage_basis", ""),
            "anchor_measure": g4_source,
        },
        "pixel_history": {
            "best": "NOT MEASURED",
            "1366": "NOT MEASURED",
            "diskwrite_fail": "NOT MEASURED",
            "label": "provisional_uncalibrated；校准前不写分数、不产生 accepted",
        },
        "contract": {
            "file": "docs/board-data/contract.json",
            "status": f"G4={totals.get('G4')} / accepted={totals.get('accepted')}",
            "roles": 0,
            "components": 0,
            "states": 5,
        },
        "next_batch": next_batch,
        "blockers": blockers,
        "g4": {
            "state_cells": totals.get("coverage_state_cells"),
            "ratio": totals.get("coverage_state_cells_ratio"),
            "source": g4_source,
            "bindings": bindings,
            "routes": g4_routes,
        },
    }


def build_governance(governance: dict, generated_at: str) -> dict:
    items = []
    for it in governance.get("subitems", []) or []:
        items.append({
            "key": it.get("key"),
            "name": it.get("name"),
            "state": derive_state(it.get("score")),
            "weight": it.get("weight"),
            "score": it.get("score"),
            "evidence": it.get("source") or it.get("formula") or "",
            "time": it.get("as_of") or "",
        })

    flags = []
    flag_defs = governance.get("flag_definitions", {}) or {}
    for key, val in (governance.get("flags", {}) or {}).items():
        if isinstance(val, bool):
            flags.append({
                "name": key,
                "state": "通过" if val else "未过",
                "note": flag_defs.get(key, ""),
            })

    external = []
    for e in governance.get("external_evidence", []) or []:
        external.append({
            "name": e.get("item"),
            "state": "已具备" if e.get("have") else "缺口",
            "note": e.get("note", ""),
        })

    drift = []
    for i, d in enumerate(governance.get("drift", []) or [], start=1):
        drift.append({
            "id": str(i),
            "title": d.get("item"),
            "state": d.get("status"),
            "note": f"{d.get('from','')} → {d.get('to','')}；来源 {d.get('source','')}",
        })

    standard = governance.get("standard", {}) or {}
    history = [
        {
            "label": "治理复合分",
            "value": str((governance.get("composite", {}) or {}).get("score")),
            "note": (governance.get("composite", {}) or {}).get("formula", ""),
        },
        {
            "label": "标准判定",
            "value": f"{standard.get('status','')} pass={standard.get('pass')} partial={standard.get('partial')} fail={standard.get('fail')} blocked={standard.get('blocked')}",
            "note": standard.get("source", ""),
        },
    ]

    return {
        "schema": "autotask-board-data/governance/v1",
        "generated_at": generated_at,
        "items": items,
        "flags": flags,
        "external_evidence": external,
        "drift": drift,
        "history": history,
        "composite": governance.get("composite", {}),
        "blockers": governance.get("blockers", []) or [],
        "flags_raw": governance.get("flags", {}),
    }


def build_chain(chain: dict, generated_at: str) -> dict:
    segments = []
    for i, s in enumerate(chain.get("segments", []) or [], start=1):
        ev = s.get("evidence", []) or []
        segments.append({
            "no": i,
            "key": s.get("id"),
            "name": s.get("name"),
            "input": s.get("input", ""),
            "output": s.get("output", ""),
            "score": s.get("score"),
            "weight": s.get("weight"),
            "boundary": s.get("source") or s.get("formula") or "",
            "evidence": [{"text": str(e), "date": ""} for e in ev],
            "note": s.get("note", ""),
        })
    return {
        "schema": "autotask-board-data/chain/v1",
        "generated_at": generated_at,
        "segments": segments,
        "note": chain.get("deliverable", ""),
        "total": chain.get("total", {}),
    }


def build_pulse(pulse: dict, generated_at: str) -> dict:
    summary = pulse.get("summary", {}) or {}
    branch_current = None
    for b in pulse.get("branches", []) or []:
        if b.get("current"):
            branch_current = b
            break
    branch_current = branch_current or {}

    branches = []
    for b in pulse.get("branches", []) or []:
        branches.append({
            "name": b.get("name"),
            "sha": b.get("sha"),
            "date": b.get("date"),
            "upstream": b.get("upstream"),
            "ahead": b.get("ahead"),
            "behind": b.get("behind"),
            "current": bool(b.get("current")),
            "note": b.get("subject", ""),
        })

    commits = []
    for c in pulse.get("commits", []) or []:
        commits.append({
            "sha": c.get("sha"),
            "date": c.get("date"),
            "author": c.get("author"),
            "message": c.get("subject") or c.get("message"),
            "direction": c.get("direction"),
            "files": c.get("files"),
        })

    uncommitted = count_uncommitted(pulse.get("uncommitted"))

    return {
        "schema": "autotask-board-data/pulse/v1",
        "generated_at": generated_at,
        "window_days": pulse.get("window_days", 7),
        "summary": {
            "commits": summary.get("commits"),
            "untracked": summary.get("uncommitted"),
            "ahead": branch_current.get("ahead"),
            "behind": branch_current.get("behind"),
            "upstream": branch_current.get("upstream"),
        },
        "branches": branches,
        "commits": commits,
        "uncommitted": uncommitted,
        "commit_note": "明细来自 docs/board-data/pulse.json（docs/board/collect_git_pulse.py 离线采集）。",
    }


def assemble(generated_at: str) -> dict:
    surfaces = load_json(CANON_DIR / "surfaces.json")
    contract = load_json(CANON_DIR / "contract.json")
    governance = load_json(CANON_DIR / "governance.json")
    chain = load_json(CANON_DIR / "chain.json")
    pulse = load_json(CANON_DIR / "pulse.json")

    project_name = project_name_from_project_md()
    thumbs = thumb_map()

    data = {
        "build_artifact": True,
        "build_tool": "prototype/board/tools/generate_baseline.py",
        "generated_at": generated_at,
        "project_name": project_name,
        "profile": build_profile(surfaces, contract, governance, chain, pulse, project_name, generated_at),
        "manifest": build_manifest(surfaces, generated_at, thumbs),
        "alignment": build_alignment(contract, generated_at),
        "governance": build_governance(governance, generated_at),
        "chain": build_chain(chain, generated_at),
        "pulse": build_pulse(pulse, generated_at),
    }
    return data


def validate(data: dict) -> list:
    errors = []
    for k in SIX_KEYS:
        if k not in data:
            errors.append(f"缺少六键之一：{k}")
    dims = data.get("profile", {}).get("scores", {}).get("dimensions", [])
    if len(dims) != 5:
        errors.append(f"profile.scores.dimensions 应为 5 项，实际 {len(dims)}")
    if len(data.get("manifest", {}).get("apps", [])) != 63:
        errors.append(f"manifest.apps 应为 63 面，实际 {len(data.get('manifest', {}).get('apps', []))}")
    if data.get("profile", {}).get("scores", {}).get("total") is not None:
        errors.append("profile.scores.total 必须为 null（总分 NOT MEASURED）")
    if data.get("profile", {}).get("scores", {}).get("shippable") is not False:
        errors.append("profile.scores.shippable 必须为 false（accepted=0）")
    return errors


ASSET_PNG_TOKEN_RE = re.compile(r"assets/prototypes/[A-Za-z0-9_./-]+\.png", re.I)


def collect_asset_paths(data: dict) -> list[str]:
    """从组装后的 sample 数据里收集实际引用的 assets/prototypes/*.png（去重排序），
    并与磁盘 assets/prototypes 取并集，保证 18 张图都进静态索引、不漏。
    注意：sample 里 sheet 截图可能是 prototype/board/assets/... 仓库相对路径，统一截成
    板内相对路径 assets/prototypes/<file>。"""
    refs = set()
    for m in ASSET_PNG_TOKEN_RE.finditer(json.dumps(data, ensure_ascii=False)):
        p = m.group(0).replace("\\", "/")
        idx = p.find("assets/prototypes/")
        refs.add(p[idx:])
    disk = {f"assets/prototypes/{p.name}" for p in ASSETS_DIR.glob("*.png")} if ASSETS_DIR.exists() else set()
    return sorted(refs | disk)


def build_asset_index_html(data: dict) -> str:
    """生成发布爬虫可见的静态资产索引（隐藏 <img src>）。

    发布爬虫只扫 HTML 静态 src / CSS url() / <link>，扫不到 BOARD_DATA JS 字符串里的
    图片路径；若只把路径放在 JS 数据里，发布打包会漏图、线上全裂。这里把每张 PNG 以
    1x1 隐藏 <img src> 写进静态 HTML 供爬虫打包；页面运行时渲染仍走 BOARD_DATA。
    每张图单独一行，便于 Select-String 逐行核对命中数。"""
    paths = collect_asset_paths(data)
    # 注意：不要在本块里写 HTML 注释（含 -->），会破坏 SHELL-DIFF 的 ALLOWED-DIFF 机器块解析；
    # 用途说明写在 README 与本函数 docstring。
    lines = [
        '<div id="asset-index" data-asset-index="publish-crawler" hidden aria-hidden="true">',
    ]
    for p in paths:
        lines.append(f'  <img src="{p}" alt="" width="1" height="1">')
    lines.append("</div>")
    return "\n".join(lines)


def render_html_bytes(data: dict) -> bytes:
    """二进制替换唯一占位符注入 BOARD_DATA，并在 </body> 前插入静态资产索引；
    除占位符替换与索引插入外，其余字节与壳模板一致。"""
    shell = SHELL_PATH.read_bytes()
    token = b"__BOARD_DATA__"
    if shell.count(token) != 1:
        raise RuntimeError(f"壳模板占位符 __BOARD_DATA__ 出现次数异常：{shell.count(token)}（应为 1）")
    payload = json.dumps(data, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    html = shell.replace(token, payload)
    index = build_asset_index_html(data).encode("utf-8")
    if b"</body>" in html:
        html = html.replace(b"</body>", index + b"\n</body>", 1)
    else:
        html = html + b"\n" + index
    return html


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="AutoTask 看板基线生成器（组装 canonical → BOARD_DATA → HTML）")
    ap.add_argument("--check", action="store_true", help="只在内存构建与自检，不写盘；成功 exit 0")
    args = ap.parse_args(argv)

    if not CANON_DIR.is_dir():
        print(f"[FAIL] canonical 目录不存在：{CANON_DIR}")
        return 1
    if not SHELL_PATH.exists():
        print(f"[FAIL] 壳模板不存在：{SHELL_PATH}")
        return 1

    registry_note = "source-registry.json 存在，已可读（覆盖率由 board_gate.py 校验）" if REGISTRY_PATH.exists() else \
        "source-registry.json 缺失：当前使用 generate_baseline.py 内置字段映射；registry 由 A 维护，gate 会校验覆盖率。"
    print(f"[INFO] {registry_note}")

    generated_at = datetime.now().astimezone().isoformat(timespec="seconds")
    try:
        data = assemble(generated_at)
        errors = validate(data)
        if errors:
            for e in errors:
                print(f"[FAIL] {e}")
            return 1
        html_bytes = render_html_bytes(data)
    except Exception as exc:  # noqa: BLE001
        print(f"[FAIL] 组装失败：{type(exc).__name__}: {exc}")
        return 1

    if args.check:
        print(f"[CHECK] 内存构建 OK：六键齐全，apps={len(data['manifest']['apps'])}，"
              f"html 字节数={len(html_bytes)}；未写盘。")
        return 0

    DATA_DIR.mkdir(parents=True, exist_ok=True)
    sample = dict(data)
    sample["build_artifact"] = True
    SAMPLE_PATH.write_text(json.dumps(sample, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    OUT_HTML.write_bytes(html_bytes)
    print(f"[WRITE] {SAMPLE_PATH.relative_to(ROOT)}")
    print(f"[WRITE] {OUT_HTML.relative_to(ROOT)} ({OUT_HTML.stat().st_size} bytes)")
    print("[DONE] 生成完成；下一步：python prototype/board/tools/board_gate.py --check")
    return 0


if __name__ == "__main__":
    sys.exit(main())
