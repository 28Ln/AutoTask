#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""G3 锚点绑定账校验器（纯 stdlib，只读仓库，不写任何文件）。

口径权威源：docs/governance/MEASUREMENT-RULES.md §3 与 design/final/contract/RULER.md §2.1。

用法：
    python tools/ui-ir/bind_anchors.py --check                 # 人类可读输出，失败退出码非 0
    python tools/ui-ir/bind_anchors.py --check --json          # 机器可读汇总（可重定向为证据 JSON）
    python tools/ui-ir/bind_anchors.py --check --no-target-probe   # 跳过 target/evidence 文件存在性 grep

规则要点：
- 绑定账 anchors[] 必须与对应契约 order[] 同序、同 id、不多不少不重复。
- class 合法：direct/component/layout/series/dynamic/exempt/unknown。
- bound 只由 direct/component/layout/series/dynamic 且 target 可解析计算；
  exempt 与 unknown 一律不计 bound，分母不缩。
- exempt 必须同时有 reason + approver + expires(YYYY-MM-DD)，且 expires 未过期；缺一即 invalid。
- unknown 必须带 note；dynamic 按尺子必须带 note（注入点说明）。
- 前五类必须有可解析 target 与至少一条 evidence；target 支持：
    <repo相对路径>#<token>   （文件存在且 token 字面命中）
    <repo相对文件路径>        （文件存在，用于组件类/文件目标）
    <裸 token>               （在 app/src/main 下 grep 命中）
"""

from __future__ import annotations

import argparse
import datetime as _dt
import json
import re
import sys
from pathlib import Path

SCHEMA_CONST = "autotask.ui-anchor-binding/v1"
POSITIVE_CLASSES = ("direct", "component", "layout", "series", "dynamic")
ALL_CLASSES = POSITIVE_CLASSES + ("exempt", "unknown")
DATE_RE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
EVIDENCE_LINE_RE = re.compile(r"(:\d+|#L?\d+)$")
SEARCH_SUFFIXES = {".kt", ".xml", ".java"}


def repo_root() -> Path:
    # tools/ui-ir/bind_anchors.py -> parents[2] = 仓库根
    return Path(__file__).resolve().parents[2]


def rel_posix(path: Path, root: Path) -> str:
    """相对仓库根的 POSIX 路径；不在仓内时回退为绝对路径字符串。"""
    try:
        return str(path.resolve().relative_to(root.resolve())).replace("\\", "/")
    except ValueError:
        return str(path).replace("\\", "/")


def load_json(path: Path):
    with path.open("r", encoding="utf-8") as fh:
        return json.load(fh)


def parse_date(value):
    if not isinstance(value, str) or not DATE_RE.match(value):
        return None
    try:
        return _dt.date.fromisoformat(value)
    except ValueError:
        return None


def strip_evidence_line(entry: str) -> str:
    """把 'path/to/file.xml:123' 或 'path/to/file.xml#L123' 还原成文件路径。"""
    return EVIDENCE_LINE_RE.sub("", entry.strip())


class TargetProbe:
    """只读 target/evidence 存在性探测；app/src/main 文本只扫一次并缓存。"""

    def __init__(self, root: Path):
        self.root = root
        self._main_texts = None

    def _main_texts_cache(self):
        if self._main_texts is None:
            cache = {}
            main_dir = self.root / "app" / "src" / "main"
            if main_dir.is_dir():
                for path in main_dir.rglob("*"):
                    if path.is_file() and path.suffix.lower() in SEARCH_SUFFIXES:
                        try:
                            cache[str(path.relative_to(self.root)).replace("\\", "/")] = \
                                path.read_text(encoding="utf-8", errors="ignore")
                        except OSError:
                            continue
            self._main_texts = cache
        return self._main_texts

    def probe_target(self, target: str):
        """返回 (ok, detail)。"""
        target = (target or "").strip()
        if not target:
            return False, "target 为空"
        if "#" in target:
            rel, token = target.split("#", 1)
            rel = rel.strip()
            token = token.strip()
            fpath = self.root / rel
            if not fpath.is_file():
                return False, f"文件不存在: {rel}"
            try:
                text = fpath.read_text(encoding="utf-8", errors="ignore")
            except OSError as exc:
                return False, f"文件不可读: {rel} ({exc})"
            if token and token not in text:
                return False, f"token 在文件中未命中: {token} @ {rel}"
            return True, f"{rel}#{token}"
        # 无 #：要么是文件路径，要么是裸 view id / 类名
        if ("/" in target or "\\" in target or Path(target).suffix):
            fpath = self.root / target
            if fpath.is_file():
                return True, target
            return False, f"文件不存在: {target}"
        # 裸 token：在 app/src/main 下 grep
        for rel, text in self._main_texts_cache().items():
            if target in text:
                return True, f"{target} -> {rel}"
        return False, f"裸 token 在 app/src/main 下未命中: {target}"

    def probe_evidence(self, entry: str):
        rel = strip_evidence_line(entry)
        if not rel:
            return False, "evidence 为空"
        if "#" in rel:  # 容错：evidence 也允许 path#token 形式
            rel = rel.split("#", 1)[0]
        fpath = self.root / rel
        if fpath.is_file():
            return True, rel
        return False, f"evidence 文件不存在: {rel}"


def resolve_contract_ref(binding_path: Path, contract_ref: str, root: Path):
    """契约相对路径：先相对绑定账目录，再相对仓库根。"""
    candidates = [binding_path.parent / contract_ref, root / contract_ref]
    for cand in candidates:
        if cand.is_file():
            return cand.resolve()
    return None


def validate_route(contract_path: Path, binding_path: Path, root: Path,
                    probe: bool, as_of_fallback: str | None = None):
    errors = []
    anchor_records = []

    try:
        contract = load_json(contract_path)
    except (OSError, json.JSONDecodeError) as exc:
        return {"route": contract_path.stem, "errors": [f"契约无法读取: {exc}"],
                "anchors": [], "totals": None}
    try:
        binding = load_json(binding_path)
    except (OSError, json.JSONDecodeError) as exc:
        return {"route": contract.get("route", contract_path.stem),
                "errors": [f"绑定账无法读取: {exc}"], "anchors": [], "totals": None}

    route = contract.get("route", contract_path.stem)
    contract_order = [a.get("id") for a in contract.get("order", [])]

    # ---- 顶层字段 ----
    if binding.get("schema") != SCHEMA_CONST:
        errors.append(f"schema 必须为 {SCHEMA_CONST}，实际 {binding.get('schema')!r}")
    if binding.get("route") != route:
        errors.append(f"route 不一致: 绑定账={binding.get('route')!r} 契约={route!r}")
    as_of = binding.get("as_of")
    as_of_date = parse_date(as_of)
    if as_of_date is None:
        errors.append(f"as_of 非法或缺失: {as_of!r}（需 YYYY-MM-DD）")
    elif as_of_fallback and as_of != as_of_fallback:
        errors.append(f"as_of={as_of} 与本次快照 {as_of_fallback} 不一致")

    contract_ref = binding.get("contract")
    resolved_contract = None
    if not isinstance(contract_ref, str) or not contract_ref.strip():
        errors.append("contract 字段缺失或非字符串")
    else:
        resolved_contract = resolve_contract_ref(binding_path, contract_ref, root)
        if resolved_contract is None:
            errors.append(f"contract 引用无法解析: {contract_ref}")
        elif resolved_contract != contract_path.resolve():
            errors.append(
                f"contract 引用指向 {resolved_contract}，与实际校验的 {contract_path.resolve()} 不一致")

    anchors = binding.get("anchors")
    if not isinstance(anchors, list):
        errors.append("anchors 必须是数组")
        anchors = []

    # ---- 集合对齐：同序、同 id、不多不少不重复 ----
    binding_ids = [a.get("id") if isinstance(a, dict) else None for a in anchors]
    if len(binding_ids) != len(contract_order):
        errors.append(
            f"锚点数量不一致: 绑定账 {len(binding_ids)} vs 契约 order {len(contract_order)}")
    if binding_ids != contract_order:
        missing = [i for i in contract_order if i not in binding_ids]
        extra = [i for i in binding_ids if i not in contract_order]
        dup = sorted({i for i in binding_ids if binding_ids.count(i) > 1})
        if missing:
            errors.append(f"缺少契约锚点: {missing}")
        if extra:
            errors.append(f"多出契约外锚点: {extra}")
        if dup:
            errors.append(f"绑定账锚点重复: {dup}")
        if not missing and not extra and not dup:
            errors.append("锚点 id 集合相同但顺序与契约 order[] 不一致")

    # ---- 逐锚点校验 ----
    prober = TargetProbe(root) if probe else None
    counts = {"anchors": len(anchors), "bound": 0, "exempt": 0, "unknown": 0, "invalid": 0}

    for idx, anchor in enumerate(anchors):
        rec = {"route": route, "index": idx, "id": None, "class": None,
               "bound": False, "target": None, "evidence_count": 0, "note": None,
               "errors": []}
        if not isinstance(anchor, dict):
            rec["errors"].append("锚点不是对象")
            counts["invalid"] += 1
            anchor_records.append(rec)
            errors.append(f"anchors[{idx}] 不是对象")
            continue

        aid = anchor.get("id")
        rec["id"] = aid
        cls = anchor.get("class")
        rec["class"] = cls
        target = anchor.get("target")
        rec["target"] = target
        evidence = anchor.get("evidence")
        note = anchor.get("note")
        rec["note"] = note if isinstance(note, str) else None
        anchor_errors = rec["errors"]

        if not isinstance(aid, str) or not aid:
            anchor_errors.append("id 缺失或非字符串")
        if cls not in ALL_CLASSES:
            anchor_errors.append(f"class 非法: {cls!r}（允许 {ALL_CLASSES}）")

        ev_list = evidence if isinstance(evidence, list) else []
        rec["evidence_count"] = len(ev_list)

        if cls == "exempt":
            counts["exempt"] += 1
            for field in ("reason", "approver", "expires"):
                val = anchor.get(field)
                if not isinstance(val, str) or not val.strip():
                    anchor_errors.append(f"exempt 缺少必填字段 {field}")
            exp_date = parse_date(anchor.get("expires"))
            if isinstance(anchor.get("expires"), str) and exp_date is None:
                anchor_errors.append("exempt.expires 不是合法 YYYY-MM-DD")
            elif exp_date is not None and as_of_date is not None and exp_date < as_of_date:
                anchor_errors.append(
                    f"exempt 已过期: expires={anchor.get('expires')} < as_of={as_of}，须重新裁决或改回实际分类")
            # exempt 不计 bound；evidence 若提供则校验文件存在
            if probe and ev_list:
                for ev in ev_list:
                    ok, detail = prober.probe_evidence(str(ev))
                    if not ok:
                        anchor_errors.append(f"evidence 不可解析: {detail}")

        elif cls == "unknown":
            counts["unknown"] += 1
            if not isinstance(note, str) or not note.strip():
                anchor_errors.append("unknown 必须带 note 说明原因")
            if probe and ev_list:
                for ev in ev_list:
                    ok, detail = prober.probe_evidence(str(ev))
                    if not ok:
                        anchor_errors.append(f"evidence 不可解析: {detail}")

        elif cls in POSITIVE_CLASSES:
            # 前五类：target 可解析 + evidence 非空
            if not isinstance(target, str) or not target.strip():
                anchor_errors.append(f"{cls} 必须含可解析 target")
            elif probe:
                ok, detail = prober.probe_target(target)
                if not ok:
                    anchor_errors.append(f"target 不可解析: {detail}")
            if not ev_list:
                anchor_errors.append(f"{cls} 必须至少有一条 evidence")
            elif probe:
                for ev in ev_list:
                    ok, detail = prober.probe_evidence(str(ev))
                    if not ok:
                        anchor_errors.append(f"evidence 不可解析: {detail}")
            if cls == "dynamic" and (not isinstance(note, str) or not note.strip()):
                anchor_errors.append("dynamic 按 MEASUREMENT-RULES §3 必须带 note（注入点说明）")
            if not anchor_errors:
                counts["bound"] += 1
                rec["bound"] = True

        else:
            # class 非法已记录；不计 bound
            pass

        if anchor_errors:
            counts["invalid"] += 1
            for msg in anchor_errors:
                errors.append(f"[{route}] {aid or f'anchors[{idx}]'}: {msg}")
        anchor_records.append(rec)

    # ---- summary 复算与比对 ----
    summary = binding.get("summary")
    if not isinstance(summary, dict):
        errors.append("summary 缺失或不是对象")
    else:
        for key in ("anchors", "bound", "exempt", "unknown", "invalid"):
            if key not in summary:
                errors.append(f"summary 缺少字段 {key}")
            elif summary[key] != counts[key]:
                errors.append(
                    f"summary.{key}={summary[key]} 与复算值 {counts[key]} 不一致")

    return {
        "route": route,
        "contract": rel_posix(contract_path, root),
        "binding": rel_posix(binding_path, root),
        "as_of": as_of,
        "counts": counts,
        "errors": errors,
        "per_anchor": anchor_records,
    }


def discover_pairs(root: Path):
    contract_dir = root / "design" / "final" / "contract"
    pairs = []
    if not contract_dir.is_dir():
        return pairs
    for contract_path in sorted(contract_dir.glob("*.contract.json")):
        binding_name = contract_path.name.replace(".contract.json", ".bindings.json")
        binding_path = contract_path.with_name(binding_name)
        pairs.append((contract_path, binding_path))
    return pairs


def run(root: Path, probe: bool, as_of: str | None):
    results = []
    global_errors = []
    for contract_path, binding_path in discover_pairs(root):
        if not binding_path.is_file():
            global_errors.append(
                f"缺少绑定账: {binding_path.relative_to(root)}（契约 {contract_path.name}）")
            results.append({
                "route": contract_path.stem.replace(".contract", ""),
                "contract": rel_posix(contract_path, root),
                "binding": None,
                "as_of": as_of,
                "counts": {"anchors": 0, "bound": 0, "exempt": 0, "unknown": 0, "invalid": 0},
                "errors": [f"缺少绑定账 {binding_path.name}"],
                "per_anchor": [],
            })
            continue
        results.append(validate_route(contract_path, binding_path, root, probe, as_of))

    totals = {"anchors": 0, "bound": 0, "exempt": 0, "unknown": 0, "invalid": 0}
    for res in results:
        for key in totals:
            totals[key] += res["counts"][key]
    ok = not global_errors and all(not r["errors"] for r in results)
    return results, totals, global_errors, ok


def print_human(results, totals, global_errors, ok, probe):
    print("G3 anchor binding check")
    print(f"  target probe: {'on' if probe else 'off (--no-target-probe)'}")
    for res in results:
        c = res["counts"]
        print(f"[{res['route']}] anchors={c['anchors']} bound={c['bound']} "
              f"exempt={c['exempt']} unknown={c['unknown']} invalid={c['invalid']}")
        for rec in res["per_anchor"]:
            mark = "OK " if rec["bound"] else ("ERR" if rec["errors"] else "   ")
            target = rec["target"] or "-"
            print(f"  {mark} {rec['id']:<12} {str(rec['class']):<10} {target}")
            for msg in rec["errors"]:
                print(f"        ✗ {msg}")
        for msg in res["errors"]:
            if not any(msg in e for e in [a for r in res["per_anchor"] for a in r["errors"]]):
                print(f"  ✗ {msg}")
    for msg in global_errors:
        print(f"✗ {msg}")
    print("-" * 60)
    print(f"TOTAL anchors={totals['anchors']} bound={totals['bound']} "
          f"exempt={totals['exempt']} unknown={totals['unknown']} invalid={totals['invalid']}")
    if ok:
        print("CHECK PASSED")
    else:
        print(f"CHECK FAILED ({totals['invalid']} anchor error(s), "
              f"{len(global_errors)} global error(s))")


def build_json(results, totals, global_errors, ok, as_of):
    per_anchor = []
    for res in results:
        for rec in res["per_anchor"]:
            per_anchor.append({
                "route": res["route"],
                "id": rec["id"],
                "class": rec["class"],
                "bound": rec["bound"],
                "target": rec["target"],
                "evidence_count": rec["evidence_count"],
                "note": rec["note"],
                "errors": rec["errors"],
            })
    return {
        "schema": SCHEMA_CONST,
        "as_of": as_of,
        "ok": ok,
        "routes": [
            {
                "route": r["route"],
                "contract": r["contract"],
                "binding": r["binding"],
                "anchors": r["counts"]["anchors"],
                "bound": r["counts"]["bound"],
                "exempt": r["counts"]["exempt"],
                "unknown": r["counts"]["unknown"],
                "invalid": r["counts"]["invalid"],
                "errors": r["errors"],
            } for r in results
        ],
        "totals": totals,
        "per_anchor": per_anchor,
        "errors": global_errors + [e for r in results for e in r["errors"]],
    }


def main(argv=None):
    parser = argparse.ArgumentParser(description="G3 锚点绑定账校验（只读）")
    parser.add_argument("--check", action="store_true", help="校验绑定账（默认模式）")
    parser.add_argument("--json", action="store_true", help="输出 JSON 汇总")
    parser.add_argument("--no-target-probe", action="store_true",
                        help="跳过 target/evidence 文件存在性 grep，仅做结构校验")
    parser.add_argument("--as-of", default=None, help="覆盖快照日期（默认取绑定账 as_of）")
    args = parser.parse_args(argv)

    root = repo_root()
    probe = not args.no_target_probe
    results, totals, global_errors, ok = run(root, probe, args.as_of)

    if args.json:
        as_of = args.as_of or next((r["as_of"] for r in results if r.get("as_of")), None)
        print(json.dumps(build_json(results, totals, global_errors, ok, as_of),
                         ensure_ascii=False, indent=2))
    else:
        print_human(results, totals, global_errors, ok, probe)

    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
