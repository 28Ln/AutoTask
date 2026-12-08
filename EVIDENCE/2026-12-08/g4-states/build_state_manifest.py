#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
build_state_manifest.py - 读取 g4-state.json，为 home/tasks 全部 50 个声明状态格
标注 MEASURED / NOT_MEASURED 原因分类，产出 state-manifest.json。

分类口径（唯一权威 docs/governance/MEASUREMENT-RULES.md §4；原因来自源码核查，不编数）：
- 不可渲染：该 (route,screenState,dataFixture) 无法在 HTML 原型或 Android debug 包同态呈现。
- 无运行时：Android 侧无确定性运行时 fixture / 无法稳定停留抓取。
- 设备不足：模拟器/设备能力不足（本轮为 0；BusBench 用 swiftshader 软件渲染成功启动）。
- 其他：以上之外。
本脚本只读 g4-state.json 与源码事实，不修改分母、不修改 g4_eval.py。
"""
from __future__ import annotations
import json
from datetime import datetime, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent
G4 = HERE / "g4-state.json"
OUT = HERE / "state-manifest.json"

CAPABILITY_FACTS = {
    "html_prototype": {
        "file": "design/final/autotask-ui-final-v2.html",
        "url_params": "screen / state(normal|empty|loading|error|denied|long) / orient / w / dev / theme；全文无 fixture/tasks/count 任务数参数（L1877 params 仅 state/orient/w/dev）。",
        "task_data": "taskData 硬编码 48 行（L1428，计数 L1541 taskData.length=48）；normal 固定渲染该数据集。",
        "empty": "renderHomeEmpty(L1902)/renderTasksEmpty(L1942) 固定归零，不接受任务数。",
        "loading_error_denied": "render() 通用状态层：loading 骨架(L2015)、error(L1997)、denied(L1999)，与任务数无关。",
    },
    "android_debug_fixture": {
        "file": "app/src/debug/java/top/xjunz/tasker/ui/platform/fixture/DebugStateFixtures.kt",
        "toggle": "files/ui_fixture.mode（TOGGLE_FILE L22），apply() L30。",
        "modes": "error 抛异常(L33)；empty tasks=[]/runs=[] (L34)；idle(L35)；running(L39)；tasks220(L40)；tasks48(L41)；logs2000(L42)；else 原样(L43)。无 tasks1/tasks12，无 loading/denied 模式。",
        "loading_runtime": "PlatformTaskListSection.renderLoading()(L211) 仅首屏 init(L200) 瞬态，resume 后被 render(L203)/renderError(L220) 取代，无 fixture 可稳定停留。",
        "denied_runtime": "home 仅可关闭通知横幅 workbench_notification_banner，按 areNotificationsEnabled 显隐(PlatformWorkbenchSection.kt L366-367)；无 denied 整态；tasks 无权限 denied 态。探针：probes/home-denied-0-tasks-android.xml/.png。",
    },
}


def classify(route: str, ss: str, fx: str) -> tuple[str, str]:
    if ss == "loading":
        return ("无运行时",
                "Android debug 包无持久 loading fixture（DebugStateFixtures.kt L33-43 无 loading 分支）；"
                "renderLoading() 仅首屏瞬态骨架（PlatformTaskListSection.kt L200/L211），无法稳定停留抓取；"
                "HTML 虽有 ?state=loading 骨架（autotask-ui-final-v2.html L2015），但缺同态 Android 运行时，不能配对。")
    if ss == "denied":
        return ("不可渲染",
                "Android 平台页未实现 denied 整态：home 仅有可关闭通知横幅 workbench_notification_banner"
                "（PlatformWorkbenchSection.kt L366-367），撤销 POST_NOTIFICATIONS 探针实证仅出现该横幅"
                "（probes/home-denied-0-tasks-android.xml/.png），与 HTML ?state=denied 通用整层"
                "（autotask-ui-final-v2.html L1999）结构不可比；tasks 无权限 denied 态。")
    if ss == "error":
        return ("不可渲染",
                "error 态由错误层取代数据：HTML ?state=error 通用错误层（L1997），Android error fixture 抛异常进入 "
                "renderError（DebugStateFixtures.kt L33；PlatformTaskListSection.kt L220）。两侧错误态均不携带可区分任务数，"
                "HTML 无任务数 fixture 参数、Android error 不注入任务，故 error/1-task、error/12-tasks、error/48-tasks、"
                "error/220-tasks 无法按 fixture 区分；仅 error/0-tasks 有同态证据（已测）。")
    if ss == "normal":
        if fx == "220-tasks":
            return ("不可渲染",
                    "HTML 原型任务数硬编码 48（taskData L1428；计数 L1541），URL 无任务数/fixture 参数（L1877），"
                    "无法渲染 normal/220-tasks；Android 虽有 tasks220 模式（DebugStateFixtures.kt L40，已抓单侧佐证 "
                    "states/tasks-normal-220-tasks/），但缺 HTML 同态侧，不能构成 G4 配对。")
        if route == "home" and fx == "48-tasks":
            return ("不可渲染",
                    "HTML home normal 为静态工作台，不随任务数 fixture 变化（无 fixture 参数）；Android tasks48 注入任务列表数据，"
                    "home 工作台不把它渲染成同构 48 任务列表，两侧 fixture 语义/结构不对齐，无法同 state+fixture 配对。")
        return ("不可渲染",
                "HTML normal 固定渲染硬编码 48 行（taskData L1428），无 0/1/12 任务数参数；Android debug 包无 normal+0/1/12 模式"
                "（仅 empty/tasks48/tasks220 等，DebugStateFixtures.kt L33-43），normal/0-tasks、normal/1-task、normal/12-tasks "
                "两侧均无法同态呈现。")
    if ss == "empty":
        return ("不可渲染",
                "HTML empty 专用渲染固定归零（renderHomeEmpty L1902 / renderTasksEmpty L1942），无任务数参数；"
                "Android empty 模式固定 tasks=emptyList()（DebugStateFixtures.kt L34，即 0 任务）。两侧 empty 都只能呈现 0-tasks，"
                "empty/1-task、empty/12-tasks、empty/48-tasks、empty/220-tasks 无法呈现。")
    return ("其他", "未归类：需人工复核。")


def main():
    g4 = json.loads(G4.read_text(encoding="utf-8"))
    cells = []
    counts = {"MEASURED": 0, "不可渲染": 0, "无运行时": 0, "设备不足": 0, "其他": 0}
    for route_rec in g4["routes"]:
        route = route_rec["route"]
        for s in route_rec["states"]:
            ss, fx, status = s["screenState"], s["dataFixture"], s["status"]
            if status != "NOT_MEASURED":
                cat = "MEASURED"
                reason = f"g4_eval 状态={status}；{s.get('pass_basis','')}"
                evidence = {
                    "diff": (s.get("evidence") or {}).get("diff"),
                    "html_ir": (s.get("evidence") or {}).get("html_ir"),
                    "android_ir": (s.get("evidence") or {}).get("android_ir"),
                    "screenshots": (s.get("evidence") or {}).get("screenshots"),
                    "anchors_measured": s.get("anchors_measured"),
                    "anchors_total": s.get("anchors_total"),
                    "pass": s.get("pass"),
                    "clipped_anchors": [c.get("anchor") for c in s.get("clipped_anchors", [])],
                    "violations": s.get("violations"),
                }
            else:
                cat, reason = classify(route, ss, fx)
                evidence = None
            counts[cat] = counts.get(cat, 0) + 1
            cells.append({
                "route": route,
                "screenState": ss,
                "dataFixture": fx,
                "g4_status": status,
                "measured": status != "NOT_MEASURED",
                "reason_category": cat,
                "reason": reason,
                "evidence": evidence,
            })

    manifest = {
        "schema": "autotask.g4-state-manifest/v1",
        "as_of": datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds"),
        "source_g4_state": "EVIDENCE/2026-12-08/g4-states/g4-state.json",
        "denominator": {"anchor_state_cells": 450, "states_total": 50, "anchors_total": 18},
        "summary": {
            "states_measured": counts["MEASURED"],
            "states_not_measured": 50 - counts["MEASURED"],
            "reason_category_counts_not_measured": {
                "不可渲染": counts["不可渲染"],
                "无运行时": counts["无运行时"],
                "设备不足": counts["设备不足"],
                "其他": counts["其他"],
            },
            "coverage_numerator": g4["global"]["coverage_numerator"],
            "coverage_denominator": g4["global"]["coverage_denominator"],
            "coverage": g4["global"]["coverage"],
            "global_g4_pass": g4["global"]["g4_pass"],
            "accepted": False,
        },
        "capability_facts": CAPABILITY_FACTS,
        "cells": cells,
    }
    OUT.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"wrote {OUT.name}")
    print(json.dumps(manifest["summary"], ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
