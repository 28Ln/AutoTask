#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""validate_data.py — docs/board/data/*.json 的 _provenance 覆盖率校验器。

唯一职责：保证看板显示数据（docs/board/data/*.json）里的每一个数值叶子
（int/float/bool；排除顶层 _provenance 自身）都在顶层 _provenance 中登记来源，
且每条 provenance 的 status/as_of/source 合法。

用法（在仓库根目录）：
    python tools/board/validate_data.py --check

退出码：
    0  全部文件 100% 覆盖，且 status/as_of/source 合法；
    1  存在未覆盖叶子、非法 provenance 条目或多余登记路径。

说明：
- 脚本按自身位置定位 repo 根（tools/board/ -> 上两级），不依赖当前工作目录。
- 只校验、不修改任何 JSON。
"""
import argparse
import json
import re
import sys
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA_DIR = ROOT / "docs" / "board" / "data"

STATUSES = {"CURRENT", "HISTORICAL", "DIAGNOSTIC", "NOT_MEASURED"}
ISO_DATE_RE = re.compile(r"^\d{4}-\d{2}-\d{2}$")


def numeric_leaves(obj, prefix=""):
    """返回 {JSON Pointer 路径: 数值}；bool 是 int 子类，按数值叶子处理。"""
    leaves = {}
    if isinstance(obj, dict):
        for key, value in obj.items():
            # 排除 _provenance 自身（顶层），它是元数据不是显示数值。
            if prefix == "" and key == "_provenance":
                continue
            leaves.update(numeric_leaves(value, f"{prefix}/{key}"))
    elif isinstance(obj, list):
        for index, value in enumerate(obj):
            leaves.update(numeric_leaves(value, f"{prefix}/{index}"))
    elif isinstance(obj, bool) or isinstance(obj, (int, float)):
        leaves[prefix] = obj
    return leaves


def validate_file(path: Path):
    """返回 (errors, leaf_count, covered_count)。"""
    errors = []
    data = json.loads(path.read_text(encoding="utf-8"))
    leaves = numeric_leaves(data)

    provenance = data.get("_provenance")
    if not isinstance(provenance, dict):
        return [f"缺少顶层 _provenance 对象（文件：{path.name}）"], len(leaves), 0

    covered = set()
    for pointer, entry in provenance.items():
        if not isinstance(entry, dict):
            errors.append(f"{pointer}: provenance 条目必须是对象 {{source, as_of, status}}")
            continue

        source = entry.get("source")
        if not isinstance(source, str) or not source.strip():
            errors.append(f"{pointer}: 缺少非空 source（真实文件+字段或可复现命令）")

        as_of = entry.get("as_of")
        if not isinstance(as_of, str) or not ISO_DATE_RE.match(as_of or ""):
            errors.append(f"{pointer}: as_of 必须是 YYYY-MM-DD 日期串，实际 {as_of!r}")
        else:
            try:
                date.fromisoformat(as_of)
            except ValueError:
                errors.append(f"{pointer}: as_of 不是合法日历日期：{as_of!r}")

        status = entry.get("status")
        if status not in STATUSES:
            errors.append(
                f"{pointer}: status={status!r} 非法，允许值：{sorted(STATUSES)}"
            )

        if pointer in leaves:
            covered.add(pointer)
        else:
            errors.append(
                f"{pointer}: provenance 路径不对应任何数值叶子（陈旧登记或拼写错误）"
            )

    for pointer, value in leaves.items():
        if pointer not in provenance:
            errors.append(f"未覆盖数值叶子：{pointer} = {value!r}")

    return errors, len(leaves), len(covered)


def main(argv=None):
    parser = argparse.ArgumentParser(
        description="校验 docs/board/data/*.json 的 _provenance 数值覆盖率"
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="严格校验模式：有缺口或非法条目时 exit 1（默认即严格）",
    )
    args = parser.parse_args(argv)

    if not DATA_DIR.is_dir():
        print(f"[FAIL] 数据目录不存在：{DATA_DIR}")
        return 1

    files = sorted(DATA_DIR.glob("*.json"))
    if not files:
        print(f"[FAIL] 未在 {DATA_DIR} 找到任何 *.json")
        return 1

    total_leaves = 0
    total_covered = 0
    all_errors = []

    for path in files:
        errors, leaf_count, covered_count = validate_file(path)
        total_leaves += leaf_count
        total_covered += covered_count
        if errors:
            print(f"[FAIL] {path.name}: {covered_count}/{leaf_count} 覆盖，{len(errors)} 个问题")
            for err in errors:
                print(f"    - {err}")
        else:
            print(
                f"[PASS] {path.name}: {covered_count}/{leaf_count} 数值叶子 100% 覆盖；"
                f"source/as_of/status 合法"
            )
        all_errors.extend(errors)

    print(f"\n合计：{total_covered}/{total_leaves} 数值叶子已覆盖；扫描 {len(files)} 个 JSON 文件")
    if all_errors:
        print("RESULT: FAIL")
        return 1
    print("RESULT: PASS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
