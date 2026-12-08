#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
g4_eval.py - AutoTask G4 几何 + 像素门槛账本（P0 定尺，as_of 2026-12-08）

纯标准库，只读输入、只写 --json 指定的输出文件。

口径（项目负责人裁决，照做，不得自创/放宽）：
1. G4 分母不缩：分母 = 契约全部锚点 × 契约声明的全部状态
   （home/tasks 均为 screenState(5) × dataFixture(5) = 每页 25 个声明状态）。
   覆盖 = 有有效几何证据的锚点数 / 总锚点数；每个状态单独跑，没跑的状态标
   NOT_MEASURED，不得剔除、不得换小分母；“可见态覆盖”只作诊断列。
   G4 通过 = 该页所有声明状态都有测量 + 总覆盖 >= 0.95 + 非裁剪轴关键偏差 <= 2dp。
2. 2dp 与滚动裁剪：滚动容器内节点交叉轴按 2dp；滚动轴只有在“节点完全可见且
   offset 与原型快照一致”时才比较，否则标 CLIPPED 并记录原因 + 截图证据路径，
   只排除该轴、不排除节点、不放宽到 4dp。tools/ui-ir/diff-ir.js 的 4dp 是工具
   容差，本脚本不修改它，账本一律 2dp。
3. 像素门槛：provisional SSIM 0.97，status=provisional_uncalibrated，只用于候选
   排序，永远不能产生 accepted=true；校准前像素列只写 NOT_MEASURED/PROVISIONAL，
   不写分数。外部项目 Sleepware 的百分比阈值不进入 AutoTask 账本。

用法：
  python tools/ui-ir/g4_eval.py --json EVIDENCE/2026-12-08/g4-eval/g4-state.json
  python tools/ui-ir/g4_eval.py --check
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from datetime import datetime, timezone
from pathlib import Path

# ---------------------------------------------------------------------------
# 硬常量：accepted 恒为 false，脚本任何路径都不得产出 true。
ACCEPTED = False

# 外部项目的百分比阈值刻意拆成两段拼接，避免该字面量作为 AutoTask 配置落盘；
# --check 仍会在产物文本里扫描它，确保它不进入账本。
FORBIDDEN_EXTERNAL_PERCENT = "1" + "2%"

# 证据 IR 里运行时 fixture 名 -> 契约声明 fixture 名（tasks48 是 debug fixture 模式名）。
FIXTURE_ALIASES = {
    "tasks48": "48-tasks",
}

# 垂直滚动容器：滚动轴 = y/h（位置与沿滚动方向的高度），交叉轴 = x/w。
SCROLL_AXES_VERTICAL = ("y", "h")
CROSS_AXES_VERTICAL = ("x", "w")
ALL_AXES = ("x", "y", "w", "h")

SCHEMA = "autotask.g4-eval/v1"


# ---------------------------------------------------------------------------
# 基础工具
def repo_root() -> Path:
    # tools/ui-ir/g4_eval.py -> parents[0]=ui-ir, [1]=tools, [2]=repo root
    return Path(__file__).resolve().parents[2]


def load_json(path: Path):
    with path.open("r", encoding="utf-8") as fh:
        return json.load(fh)


def rel(path: Path, root: Path) -> str:
    try:
        return path.resolve().relative_to(root.resolve()).as_posix()
    except ValueError:
        return path.as_posix()


def normalize_fixture(raw: str | None, declared: list[str]) -> str:
    """把证据里的 fixture 名归一到契约声明名；无法识别时原样返回（交由匹配失败处理）。"""
    if not raw:
        return ""
    if raw in declared:
        return raw
    if raw in FIXTURE_ALIASES:
        return FIXTURE_ALIASES[raw]
    m = re.match(r"^tasks?(\d+)$", raw.strip(), re.IGNORECASE)
    if m:
        candidate = f"{m.group(1)}-tasks"
        if candidate in declared:
            return candidate
    return raw


def round3(value):
    if value is None:
        return None
    return round(float(value), 3)


# ---------------------------------------------------------------------------
# 证据发现：扫描 evidence-root 下 */diff-*.json，读 diff + 两侧 IR。
def discover_evidence(root: Path, evidence_root: Path):
    """返回 {(route, screenState, dataFixture): evidence_dict}。"""
    evidence_map: dict[tuple, dict] = {}
    warnings: list[str] = []
    if not evidence_root.exists():
        return evidence_map, [f"evidence root not found: {evidence_root}"]

    diff_files = sorted(evidence_root.glob("*/diff-*.json"))
    for diff_path in diff_files:
        diff = load_json(diff_path)
        html_rel = diff.get("html")
        android_rel = diff.get("android")
        html_ir = load_json(root / html_rel) if html_rel and (root / html_rel).exists() else {}
        android_ir = load_json(root / android_rel) if android_rel and (root / android_rel).exists() else {}

        route = html_ir.get("route") or android_ir.get("route") or ""
        screen_state = html_ir.get("screenState") or android_ir.get("screenState") or ""
        raw_fixture = html_ir.get("dataFixture") or android_ir.get("dataFixture") or ""

        # 截图证据：pair 目录内 png + evidence-root 根目录 png，按 route/state 文件名匹配。
        screenshots: list[str] = []
        pair_dir = diff_path.parent
        candidates = list(pair_dir.glob("*.png")) + list(evidence_root.glob("*.png"))
        for png in sorted(set(candidates)):
            name = png.name.lower()
            if route and route.lower() not in name:
                continue
            if screen_state and screen_state.lower() not in name:
                continue
            screenshots.append(rel(png, root))

        comparable = bool(diff.get("comparable"))
        reasons = list(diff.get("comparability", {}).get("reasons", []) or [])

        evidence = {
            "diff_path": rel(diff_path, root),
            "html_ir_path": rel(root / html_rel, root) if html_rel else None,
            "android_ir_path": rel(root / android_rel, root) if android_rel else None,
            "html_ir": html_ir,
            "android_ir": android_ir,
            "diff": diff,
            "route": route,
            "screenState": screen_state,
            "raw_fixture": raw_fixture,
            "comparable": comparable,
            "comparability_reasons": reasons,
            "screenshots": screenshots,
        }

        # fixture 归一需要契约声明列表；这里先存原始键，构建路由时再归一。
        key_raw = (route, screen_state, raw_fixture)
        if key_raw in evidence_map:
            warnings.append(f"duplicate evidence for {key_raw}: {diff_path.name}")
            continue
        evidence_map[key_raw] = evidence

    return evidence_map, warnings


def find_evidence(evidence_map: dict, route: str, state: str, fixture: str,
                  declared_fixtures: list[str]):
    """按归一后的 (route,state,fixture) 找证据；兼容原始 fixture 名键。"""
    for (r, s, f_raw), ev in evidence_map.items():
        if r != route or s != state:
            continue
        if normalize_fixture(f_raw, declared_fixtures) == fixture:
            return ev
    return None


# ---------------------------------------------------------------------------
# 单状态判定
def clipped_reason(anchor: str, delta: dict, hcd: bool, h_sec: dict, a_sec: dict) -> str:
    h_cb = bool((h_sec or {}).get("clippedBottom"))
    a_cb = bool((a_sec or {}).get("clippedBottom"))
    h_touch_clipped = sum(1 for t in (h_sec or {}).get("touchTargets", []) if t.get("clipped"))
    a_touch_clipped = sum(1 for t in (a_sec or {}).get("touchTargets", []) if t.get("clipped"))
    return (
        f"锚点 {anchor} 位于垂直滚动容器内，滚动轴(y/h)不满足“节点完全可见且 offset 与原型快照一致”，"
        f"按口径只排除 y/h 轴、不排除节点、不放宽到 4dp。"
        f"diff.heightChromeDependent={hcd}；HTML clippedBottom={h_cb}（clipped 触控目标 {h_touch_clipped}），"
        f"Android clippedBottom={a_cb}（clipped 触控目标 {a_touch_clipped}）。"
        f"diff delta y={delta.get('y')} h={delta.get('h')} 属滚动轴量；IR 未记录滚动 offset 一致证据，"
        f"故 y/h 标 CLIPPED；交叉轴 x={delta.get('x')} w={delta.get('w')} 仍按 2dp 判定。"
    )


def evaluate_state(route: str, contract: dict, screen_state: str, data_fixture: str,
                   evidence, delta_dp: float):
    anchors = [o["id"] for o in contract.get("order", [])]
    total = len(anchors)
    base = {
        "schema": "autotask.g4-state/v1",
        "route": route,
        "screenState": screen_state,
        "dataFixture": data_fixture,
        "accepted": ACCEPTED,
    }

    if evidence is None:
        return {
            **base,
            "status": "NOT_MEASURED",
            "anchors_total": total,
            "anchors_measured": 0,
            "measured_anchors": [],
            "unmeasured_anchors": list(anchors),
            "clipped_anchors": [],
            "max_delta_non_scroll_dp": None,
            "pass": False,
            "pass_basis": "无该 (route,screenState,dataFixture) 的 diff/IR 证据；按口径不得剔除、不得换小分母。",
            "evidence": None,
        }

    if not evidence["comparable"]:
        return {
            **base,
            "status": "NOT_MEASURED",
            "anchors_total": total,
            "anchors_measured": 0,
            "measured_anchors": [],
            "unmeasured_anchors": list(anchors),
            "clipped_anchors": [],
            "max_delta_non_scroll_dp": None,
            "pass": False,
            "pass_basis": "证据存在但 diff.comparable=false：" + "; ".join(evidence["comparability_reasons"]),
            "evidence": _evidence_block(evidence),
        }

    diff = evidence["diff"]
    diff_sections = {s["id"]: s for s in diff.get("sections", [])}
    h_sections = {s["id"]: s for s in evidence["html_ir"].get("sections", [])}
    a_sections = {s["id"]: s for s in evidence["android_ir"].get("sections", [])}

    measured: list[str] = []
    unmeasured: list[str] = []
    clipped_anchors: list[dict] = []
    violations: list[dict] = []
    max_non_scroll = 0.0

    for aid in anchors:
        sec = diff_sections.get(aid)
        bounds = (sec or {}).get("bounds") or {}
        delta = bounds.get("delta")
        comparable = bool(bounds.get("comparable")) and delta is not None
        if not comparable:
            unmeasured.append(aid)
            continue

        measured.append(aid)
        hcd = bool(bounds.get("heightChromeDependent"))
        if hcd:
            # 垂直滚动裁剪：y/h 为滚动轴，排除；x/w 交叉轴按 2dp。
            evaluated = CROSS_AXES_VERTICAL
            excluded = SCROLL_AXES_VERTICAL
            clipped_anchors.append({
                "anchor": aid,
                "excluded_axes": list(excluded),
                "delta_excluded": {a: delta.get(a) for a in excluded},
                "delta_evaluated": {a: delta.get(a) for a in evaluated},
                "reason": clipped_reason(aid, delta, hcd, h_sections.get(aid), a_sections.get(aid)),
                "evidence": _evidence_block(evidence),
            })
        else:
            evaluated = ALL_AXES

        for axis in evaluated:
            value = abs(delta.get(axis, 0) or 0)
            max_non_scroll = max(max_non_scroll, value)
            if value > delta_dp:
                violations.append({
                    "anchor": aid,
                    "axis": axis,
                    "delta": delta.get(axis),
                    "limit_dp": delta_dp,
                })

    if clipped_anchors:
        status = "CLIPPED_ANCHOR"
    elif len(measured) == total:
        status = "MEASURED"
    else:
        status = "PARTIAL"

    geometry_pass = (not violations) and max_non_scroll <= delta_dp
    pass_basis = (
        "已测可比锚点的非裁剪轴偏差均 <= 2dp；滚动裁剪轴已按口径排除（只排除轴、不排除节点）。"
        "状态级 pass 只代表已测几何；G4 页面通过另需全部声明状态有测量且总覆盖 >= 0.95。"
    )
    if violations:
        pass_basis = "存在非裁剪轴关键偏差 > 2dp：" + json.dumps(violations, ensure_ascii=False)

    return {
        **base,
        "status": status,
        "anchors_total": total,
        "anchors_measured": len(measured),
        "measured_anchors": measured,
        "unmeasured_anchors": unmeasured,
        "clipped_anchors": clipped_anchors,
        "max_delta_non_scroll_dp": round3(max_non_scroll),
        "violations": violations,
        "pass": bool(geometry_pass),
        "pass_basis": pass_basis,
        "evidence": _evidence_block(evidence),
    }


def _evidence_block(evidence: dict):
    return {
        "diff": evidence["diff_path"],
        "html_ir": evidence["html_ir_path"],
        "android_ir": evidence["android_ir_path"],
        "screenshots": evidence["screenshots"],
        "comparable": evidence["comparable"],
        "comparability_reasons": evidence["comparability_reasons"],
        "raw_fixture": evidence["raw_fixture"],
    }


# ---------------------------------------------------------------------------
# 页面级 / 全局汇总
def build_route(route: str, contract: dict, evidence_map: dict, delta_dp: float):
    screen_states = contract.get("stateModel", {}).get("screenState", [])
    data_fixtures = contract.get("stateModel", {}).get("dataFixture", [])
    anchors = [o["id"] for o in contract.get("order", [])]
    anchors_total = len(anchors)
    declared_states = len(screen_states) * len(data_fixtures)

    state_records = []
    for ss in screen_states:
        for fx in data_fixtures:
            ev = find_evidence(evidence_map, route, ss, fx, data_fixtures)
            state_records.append(evaluate_state(route, contract, ss, fx, ev, delta_dp))

    measured_states = [r for r in state_records if r["status"] != "NOT_MEASURED"]
    numerator = sum(r["anchors_measured"] for r in measured_states)
    denominator = anchors_total * declared_states
    coverage = numerator / denominator if denominator else 0.0

    union: set[str] = set()
    for r in measured_states:
        union.update(r["measured_anchors"])
    union_coverage = len(union) / anchors_total if anchors_total else 0.0

    max_delta = None
    for r in measured_states:
        if r["max_delta_non_scroll_dp"] is not None:
            max_delta = max(max_delta or 0.0, r["max_delta_non_scroll_dp"])

    all_measured = len(measured_states) == declared_states
    coverage_meets = coverage >= 0.95
    geometry_pass = bool(measured_states) and all(r["pass"] for r in measured_states)
    g4_pass = all_measured and coverage_meets and geometry_pass

    missing = [f"{r['screenState']}/{r['dataFixture']}" for r in state_records
               if r["status"] == "NOT_MEASURED"]
    fail_reasons = []
    if not all_measured:
        fail_reasons.append(
            f"仅 {len(measured_states)}/{declared_states} 个声明状态有测量，缺 {len(missing)} 个；"
            "不得用小分母或可见态覆盖替代。"
        )
    if not coverage_meets:
        fail_reasons.append(f"G4 覆盖 {coverage:.4f}（{numerator}/{denominator}）< 0.95。")
    if not geometry_pass:
        fail_reasons.append("存在非裁剪轴关键偏差 > 2dp。")
    if not measured_states:
        fail_reasons.append("无任何测量证据。")

    return {
        "schema": "autotask.g4-route/v1",
        "route": route,
        "anchors_total": anchors_total,
        "declared_states_total": declared_states,
        "states_measured": len(measured_states),
        "states_not_measured": len(missing),
        "missing_states": missing,
        "coverage_numerator": numerator,
        "coverage_denominator": denominator,
        "coverage": round3(coverage),
        "measured_anchor_union": sorted(union),
        "measured_anchor_union_coverage": round3(union_coverage),
        "measured_anchor_union_note": "诊断列：有测量锚点并集 / 本页锚点数；不能替代 anchor×state 分母覆盖。",
        "max_delta_non_scroll_dp": round3(max_delta),
        "all_declared_states_measured": all_measured,
        "coverage_meets_min": coverage_meets,
        "geometry_pass": geometry_pass,
        "g4_pass": bool(g4_pass),
        "fail_reasons": fail_reasons,
        "states": state_records,
        "accepted": ACCEPTED,
    }


def build_result(root: Path, thresholds: dict, evidence_root: Path):
    contracts = {
        "home": load_json(root / "design/final/contract/home.contract.json"),
        "tasks": load_json(root / "design/final/contract/tasks.contract.json"),
    }
    evidence_map, warnings = discover_evidence(root, evidence_root)
    delta_dp = float(thresholds["g4"]["delta_dp"])

    routes = [build_route("home", contracts["home"], evidence_map, delta_dp),
              build_route("tasks", contracts["tasks"], evidence_map, delta_dp)]

    anchors_total = sum(r["anchors_total"] for r in routes)
    state_cells = sum(r["declared_states_total"] for r in routes)
    anchor_state_cells = sum(r["coverage_denominator"] for r in routes)
    numerator = sum(r["coverage_numerator"] for r in routes)
    union_count = sum(len(r["measured_anchor_union"]) for r in routes)
    coverage = numerator / anchor_state_cells if anchor_state_cells else 0.0
    union_coverage = union_count / anchors_total if anchors_total else 0.0

    return {
        "schema": SCHEMA,
        "as_of": thresholds.get("as_of"),
        "generated_at": datetime.now(timezone.utc).isoformat(),
        "thresholds_source": "design/final/contract/thresholds.json",
        "denominator": {
            "rule": thresholds["g4"]["denominator"],
            "anchors_total": anchors_total,
            "declared_states_per_route": 25,
            "state_cells_total": state_cells,
            "anchor_state_cells_total": anchor_state_cells,
            "note": "分母 = 契约全部锚点 × 全部声明状态（home/tasks 各 5×5=25）；未跑状态标 NOT_MEASURED，不剔除、不换小分母。",
        },
        "routes": routes,
        "global": {
            "coverage_numerator": numerator,
            "coverage_denominator": anchor_state_cells,
            "coverage": round3(coverage),
            "measured_anchor_union": union_count,
            "measured_anchor_union_coverage": round3(union_coverage),
            "measured_anchor_union_denominator": anchors_total,
            "g4_pass": all(r["g4_pass"] for r in routes),
        },
        "pixel": {
            "status": "NOT_MEASURED",
            "metric": thresholds["pixel"]["metric"],
            "score": None,
            "threshold_config": thresholds["pixel"]["threshold"],
            "threshold_status": thresholds["pixel"]["status"],
            "use": thresholds["pixel"]["use"],
            "accepted": ACCEPTED,
            "note": "校准前像素列只写 NOT_MEASURED；provisional 0.97 仅候选排序，永不产生 accepted=true。",
        },
        "evidence_warnings": warnings,
        "accepted": ACCEPTED,
    }


# ---------------------------------------------------------------------------
# --check 自检
def walk_accepted(node):
    """递归收集所有 accepted 字段值。"""
    found = []
    if isinstance(node, dict):
        for k, v in node.items():
            if k == "accepted":
                found.append(v)
            else:
                found.extend(walk_accepted(v))
    elif isinstance(node, list):
        for item in node:
            found.extend(walk_accepted(item))
    return found


def run_check(root: Path, thresholds_path: Path, evidence_root: Path, output_path: Path | None):
    checks = []

    def add(name, ok, detail=""):
        checks.append((name, bool(ok), detail))

    thresholds = load_json(thresholds_path)
    g4 = thresholds.get("g4", {})
    px = thresholds.get("pixel", {})

    add("threshold schema", thresholds.get("schema") == "autotask.ui-thresholds/v1",
        thresholds.get("schema"))
    add("g4 coverage_min=0.95", g4.get("coverage_min") == 0.95, str(g4.get("coverage_min")))
    add("g4 delta_dp=2", g4.get("delta_dp") == 2, str(g4.get("delta_dp")))
    add("g4 tool_delta_dp=4 (工具容差不改)", g4.get("tool_delta_dp") == 4, str(g4.get("tool_delta_dp")))
    add("g4 denominator 口径", g4.get("denominator") == "contract_anchors_x_declared_states",
        str(g4.get("denominator")))
    add("g4 clipped 轴级排除口径", "axis_only_excluded" in str(g4.get("clipped", "")),
        str(g4.get("clipped")))
    add("pixel metric=ssim", px.get("metric") == "ssim", str(px.get("metric")))
    add("pixel threshold=0.97", px.get("threshold") == 0.97, str(px.get("threshold")))
    add("pixel status=provisional_uncalibrated", px.get("status") == "provisional_uncalibrated",
        str(px.get("status")))
    add("pixel can_produce_accepted=false", px.get("can_produce_accepted") is False,
        str(px.get("can_produce_accepted")))
    cal = px.get("calibration_required", {})
    add("pixel 校准条件 3 surfaces/same_state/same_viewport",
        cal.get("surfaces_min") == 3 and cal.get("same_state") is True and cal.get("same_viewport") is True,
        json.dumps(cal, ensure_ascii=False))

    thresholds_text = thresholds_path.read_text(encoding="utf-8")
    add("thresholds.json 不含外部百分比字面量", FORBIDDEN_EXTERNAL_PERCENT not in thresholds_text,
        "forbidden token absent")

    result = build_result(root, thresholds, evidence_root)
    result_text = json.dumps(result, ensure_ascii=False, indent=2)
    add("g4-state 产物不含外部百分比字面量", FORBIDDEN_EXTERNAL_PERCENT not in result_text,
        "forbidden token absent")

    accepted_values = walk_accepted(result)
    add("accepted 恒为 false（内存结果）", accepted_values and all(v is False for v in accepted_values),
        f"{len(accepted_values)} 个 accepted 字段全部 false")

    # 分母数学锁：18 锚点 / 50 状态格 / 450 锚点-状态格；当前证据 16 个有效几何格、11 个并集锚点。
    den = result["denominator"]
    add("分母数学 18/50/450",
        den["anchors_total"] == 18 and den["state_cells_total"] == 50
        and den["anchor_state_cells_total"] == 450,
        f"{den['anchors_total']}/{den['state_cells_total']}/{den['anchor_state_cells_total']}")
    add("当前有效几何格 16 / 并集 11",
        result["global"]["coverage_numerator"] == 16
        and result["global"]["measured_anchor_union"] == 11,
        f"{result['global']['coverage_numerator']} / {result['global']['measured_anchor_union']}")
    home = next(r for r in result["routes"] if r["route"] == "home")
    tasks = next(r for r in result["routes"] if r["route"] == "tasks")
    add("home 4/250、tasks 12/200",
        home["coverage_numerator"] == 4 and home["coverage_denominator"] == 250
        and tasks["coverage_numerator"] == 12 and tasks["coverage_denominator"] == 200,
        f"home {home['coverage_numerator']}/{home['coverage_denominator']}; "
        f"tasks {tasks['coverage_numerator']}/{tasks['coverage_denominator']}")
    add("两页 G4 均不通过（覆盖远低于 95% 且状态未跑全）",
        home["g4_pass"] is False and tasks["g4_pass"] is False and result["global"]["g4_pass"] is False,
        "g4_pass=false")

    # 落盘产物（若已生成）也要自检。
    if output_path and output_path.exists():
        on_disk = load_json(output_path)
        disk_text = output_path.read_text(encoding="utf-8")
        add("落盘 g4-state.json accepted 全 false",
            all(v is False for v in walk_accepted(on_disk)), "on-disk accepted")
        add("落盘 g4-state.json 不含外部百分比字面量",
            FORBIDDEN_EXTERNAL_PERCENT not in disk_text, "on-disk forbidden token")

    summary_path = root / "EVIDENCE/2026-12-08/g4-eval/SUMMARY.md"
    if summary_path.exists():
        summary_text = summary_path.read_text(encoding="utf-8")
        add("SUMMARY.md 不含外部百分比字面量",
            FORBIDDEN_EXTERNAL_PERCENT not in summary_text, "SUMMARY forbidden token")

    print("== g4_eval.py --check ==")
    failed = 0
    for name, ok, detail in checks:
        mark = "PASS" if ok else "FAIL"
        if not ok:
            failed += 1
        print(f"[{mark}] {name}" + (f" -- {detail}" if detail and not ok else ""))
    print(f"-- {len(checks) - failed}/{len(checks)} passed, {failed} failed")
    return 0 if failed == 0 else 1


# ---------------------------------------------------------------------------
def main(argv=None):
    parser = argparse.ArgumentParser(description="AutoTask G4 几何+像素门槛账本（纯 stdlib）")
    parser.add_argument("--json", dest="json_out", default=None,
                        help="输出 g4-state.json 的路径（相对仓库根或绝对路径）")
    parser.add_argument("--check", action="store_true", help="自检阈值口径/禁用字面量/accepted 全 false")
    parser.add_argument("--root", default=None, help="仓库根目录（默认按脚本位置推导）")
    parser.add_argument("--thresholds", default=None, help="thresholds.json 路径")
    parser.add_argument("--evidence-root", default=None, help="recheck 证据根目录")
    args = parser.parse_args(argv)

    root = Path(args.root).resolve() if args.root else repo_root()
    thresholds_path = Path(args.thresholds) if args.thresholds else root / "design/final/contract/thresholds.json"
    evidence_root = Path(args.evidence_root) if args.evidence_root else root / "EVIDENCE/2026-12-06/recheck"

    if args.check:
        output_path = Path(args.json_out) if args.json_out else (
            root / "EVIDENCE/2026-12-08/g4-eval/g4-state.json")
        return run_check(root, thresholds_path, evidence_root, output_path)

    thresholds = load_json(thresholds_path)
    result = build_result(root, thresholds, evidence_root)

    if args.json_out:
        out_path = Path(args.json_out)
        if not out_path.is_absolute():
            out_path = root / out_path
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"wrote {rel(out_path, root)}")
    else:
        print(json.dumps(result, ensure_ascii=False, indent=2))

    for route in result["routes"]:
        print(f"[{route['route']}] states={route['states_measured']}/{route['declared_states_total']} "
              f"coverage={route['coverage']} ({route['coverage_numerator']}/{route['coverage_denominator']}) "
              f"union={route['measured_anchor_union_coverage']} "
              f"max_non_scroll={route['max_delta_non_scroll_dp']} g4_pass={route['g4_pass']}")
    print(f"[global] coverage={result['global']['coverage']} "
          f"union={result['global']['measured_anchor_union']}/{result['global']['measured_anchor_union_denominator']} "
          f"g4_pass={result['global']['g4_pass']} accepted={result['accepted']}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
