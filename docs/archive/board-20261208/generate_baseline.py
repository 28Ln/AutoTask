#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""AutoTask 项目控制室基线生成器（单文件、六视图、可点开证据）。

纯 stdlib。读 docs/board-data/*.json（canonical 上游盘点冻结副本，不重算、不改数），
只读 ../.. /STATE.json 的 blockers，从 ../../design/final/previews 复制 14 张暗色页面预览，
生成 AUTOTASK-BASELINE.html（CSS/JS 内联，无外链资源）。

用法：
    python generate_baseline.py          # 重跑即重写 HTML
    python generate_baseline.py --check  # 生成并跑自检，失败退出码非 0
"""
from __future__ import annotations

import argparse
import datetime as _dt
import html as _html
import json
import re
import shutil
import sys
from pathlib import Path

BOARD_DIR = Path(__file__).resolve().parent
# ARCHIVED 2026-12-09：本生成器随旧板整体归档到 docs/archive/board-20261208/，
# 已由 prototype/board/tools/generate_baseline.py 取代；此处保留只读可跑，供追溯。
# canonical 显示数据在 docs/board-data（2026-12-09 起），只读、不复制数字。
REPO_ROOT = BOARD_DIR.parents[2]
DATA_DIR = REPO_ROOT / "docs" / "board-data"
ASSET_DIR = BOARD_DIR / "assets" / "prototypes"
OUT_HTML = BOARD_DIR / "AUTOTASK-BASELINE.html"
PREVIEW_SRC = REPO_ROOT / "design" / "final" / "previews"
STATE_PATH = REPO_ROOT / "STATE.json"

ROUTES = [
    ("board", "进度看板"),
    ("prototypes", "原型全量"),
    ("contract", "契约矩阵"),
    ("governance", "治理账面"),
    ("chain", "全链路"),
    ("pulse", "变更脉搏"),
]
GATES = ["G1", "G2", "G3", "G4", "G5"]
KIND_LABEL = {"page": "页面", "dialog": "弹框", "sheet": "Sheet", "system": "系统", "login": "登录"}


# ---------------------------------------------------------------- 基础工具
def e(value) -> str:
    """HTML 转义；None -> 空串。"""
    if value is None:
        return ""
    return _html.escape(str(value), quote=True)


def pct(value, digits: int = 1) -> str:
    if value is None:
        return "NOT MEASURED"
    return f"{value * 100:.{digits}f}%"


def plain(value) -> str:
    return "NOT MEASURED" if value is None else str(value)


def load_json(name: str):
    p = DATA_DIR / name
    with p.open(encoding="utf-8") as f:
        return json.load(f)


# 呈现层脱敏：旧尺子的废弃百分比字面量不得出现在页面（含内嵌 inspector JSON 岛）。
# 只改内存副本，绝不回写 data/*.json；检测 needle 用拼接构造，避免生成器源码自命中。
FORBIDDEN_PERCENT = "12" + "%"
_FORBIDDEN_REPLACEMENT = "旧百分比阈值（P0 尺子已废弃，见 design/final/contract/RULER.md）"


def sanitize_text(value: str) -> str:
    return value.replace(FORBIDDEN_PERCENT, _FORBIDDEN_REPLACEMENT) if isinstance(value, str) else value


def sanitize_obj(obj):
    if isinstance(obj, dict):
        return {k: sanitize_obj(v) for k, v in obj.items()}
    if isinstance(obj, list):
        return [sanitize_obj(v) for v in obj]
    if isinstance(obj, str):
        return sanitize_text(obj)
    return obj


def sync_assets() -> list[str]:
    """从 design/final/previews 复制 14 张 *-dark.png 到 assets/prototypes（仅复制，不删除）。"""
    ASSET_DIR.mkdir(parents=True, exist_ok=True)
    copied = []
    if PREVIEW_SRC.is_dir():
        for src in sorted(PREVIEW_SRC.glob("*-dark.png")):
            dst = ASSET_DIR / src.name
            if not dst.exists() or dst.stat().st_size != src.stat().st_size:
                shutil.copy2(src, dst)
                copied.append(src.name)
    return copied


def asset_map() -> dict[str, str]:
    """surface id -> 相对 HTML 的图片路径（按文件名 NN-<id>-dark.png 发现）。"""
    mapping = {}
    if ASSET_DIR.is_dir():
        for p in sorted(ASSET_DIR.glob("*-dark.png")):
            m = re.match(r"^\d+-([a-z0-9-]+)-dark\.png$", p.name)
            if m:
                mapping[m.group(1)] = f"assets/prototypes/{p.name}"
    return mapping


def read_state_blockers() -> list[str]:
    """只读仓库根 STATE.json 的 blockers；缺失时返回空列表（不复制第二份 STATE）。"""
    if not STATE_PATH.is_file():
        return []
    try:
        data = json.loads(STATE_PATH.read_text(encoding="utf-8"))
        return [str(x) for x in data.get("blockers", [])]
    except Exception:
        return []


# ---------------------------------------------------------------- inspector 数据
def make_inspect(surface, amap):
    sid = surface["id"]
    shot = amap.get(sid) if surface.get("kind") == "page" else None
    fields = [
        ["ID", sid],
        ["名称", surface.get("name")],
        ["类型", KIND_LABEL.get(surface.get("kind"), surface.get("kind"))],
        ["阶段", surface.get("stage")],
        ["状态", surface.get("status_class")],
        ["原型存在", "是" if surface.get("prototype_exists") else "不是"],
        ["生产入口", surface.get("production_entry") or "无（已移除）"],
        ["accepted", "true" if surface.get("accepted") else "false"],
    ]
    return {
        "title": surface.get("name") or sid,
        "subtitle": f"surface · {sid}",
        "fields": fields,
        "evidence": list(surface.get("evidence") or []),
        "note": surface.get("note") or "",
        "screenshot": shot or "",
    }


def make_contract_inspect(row):
    g = row.get("gates") or {}
    geo = row.get("geometry") or {}
    pix = row.get("pixel") or {}
    fields = [
        ["ID", row.get("id")],
        ["名称", row.get("name")],
        ["任务", ", ".join(row.get("task_ids") or []) or "无"],
        ["阶段", row.get("stage")],
        ["G1-G5", " ".join(f"{k}={'PASS' if g.get(k) else '否'}" for k in GATES)],
        ["anchors", plain(row.get("anchors"))],
        ["bound", plain(row.get("bound"))],
        ["coverage", pct(row.get("coverage")) if row.get("coverage") is not None else "NOT MEASURED"],
        ["geometry.max_delta_dp", plain(geo.get("max_delta_dp"))],
        ["geometry.tool_threshold_dp", plain(geo.get("tool_threshold_dp"))],
        ["pixel.diff_pct", plain(pix.get("diff_pct"))],
        ["accepted", "true" if row.get("accepted") else "false"],
    ]
    return {
        "title": row.get("name") or row.get("id"),
        "subtitle": f"contract row · {row.get('id')}",
        "fields": fields,
        "evidence": list(row.get("evidence") or []),
        "note": row.get("note") or "",
        "screenshot": "",
    }


def build_inspect(surfaces, contract, governance, chain, pulse, state_blockers, amap):
    insp = {}
    # 六张 KPI 卡（含 NOT MEASURED 卡）
    _den = surfaces["denominator"]; _t = contract["totals"]
    kpi_payload = [
        ("surface-cover", "面覆盖 20/63", "surfaces.json · denominator",
         [["measured", _den["by_state"]["measured"]], ["total", _den["total"]],
          ["no_prototype", _den["by_state"]["no_prototype"]], ["deprecated", _den["by_state"]["deprecated"]]],
         "measured=两面都存在且经审计的状态计数，不是完成度分数。"),
        ("contract-cover", "契约覆盖 14/63（有账面）", "contract.json · totals",
         [["surfaces", _t["surfaces"]], ["accepted", _t["accepted"]]],
         "14 面有契约行；accepted=0，有账面 ≠ 已验收。"),
        ("state-cell-cover", f"状态格覆盖 {_t.get('coverage_state_cells')}", "contract.json · totals.coverage_state_cells",
         [["cells", _t.get("coverage_state_cells")], ["ratio", _t.get("coverage_state_cells_ratio")],
          ["basis", _t.get("coverage_basis")],
          ["诊断列·锚点并集", f"{_t['coverage_ratio_contracted_surfaces'] * 100:.1f}%（11/18，仅 home/tasks）"]],
         f"账本分母＝锚点×声明状态（home/tasks 各 10/8 锚点×25 态=450，{_t.get('coverage_state_cells')}）；未跑状态计入分母、标 NOT MEASURED，不缩分母。锚点并集 61.1% 仅诊断列，不替代账本。"),
        ("gov", "治理复合 56.4", "governance.json · composite",
         [["score", governance["composite"]["score"]], ["formula", governance["composite"].get("formula")]],
         governance["composite"].get("note", "")),
        ("chain", "全链路 43.7", "chain.json · total",
         [["score", chain["total"]["score"]], ["formula", chain["total"].get("formula")]],
         chain.get("deliverable", "")),
        ("ruler", "原型保真 RULER 总分 NOT MEASURED", "design/final/contract/RULER.md §4",
         [["structure", f"{round(_t['bound'] / _t['anchors'] * 100) if _t.get('anchors') else 'NOT MEASURED'}（{_t.get('bound')}/{_t.get('anchors')} 锚点绑定；仅 {_t.get('machine_contracts', 2)}/{_den['total']} 面有机器契约）"],
          ["pixel", "NOT MEASURED（provisional SSIM 0.97 未校准）"],
          ["coverage", f"{_t.get('coverage_state_cells_ratio', 0) * 100:.1f}%（{_t.get('coverage_state_cells')} 状态格）"],
          ["assets", "PARTIAL（2/4 子项）"],
          ["总分", "NOT MEASURED（闸门未过，不合成）"]],
         "四因子权重 structure 0.30 / pixel 0.30 / coverage 0.20 / assets 0.20；pixel 未转正、面级覆盖不足 90%，总分固定 NOT MEASURED。公式来源 design/final/contract/RULER.md。"),
    ]
    for key, title, sub, fields, note in kpi_payload:
        insp[f"kpi:{key}"] = {"title": title, "subtitle": sub, "fields": fields, "evidence": [], "note": note, "screenshot": ""}
    for s in surfaces["surfaces"]:
        insp[f"surface:{s['id']}"] = make_inspect(s, amap)
    for r in contract["rows"]:
        insp[f"contract:{r['id']}"] = make_contract_inspect(r)
    for sub in governance["subitems"]:
        insp[f"gov:{sub['key']}"] = {
            "title": sub["name"], "subtitle": f"治理子项 · {sub['key']} · 权重 {sub['weight']}",
            "fields": [
                ["分数", sub["score"]], ["权重", sub["weight"]], ["来源", sub.get("source")],
                ["as_of", sub.get("as_of")], ["tier", sub.get("tier")],
                ["历史判断", "是" if sub.get("historical") else "否（本轮 E0+E1）"],
            ],
            "evidence": list(sub.get("evidence") or []), "note": sub.get("formula") or "", "screenshot": "",
        }
    for key in ("formal_release_ready", "controlled_handoff_ready", "installer_signed"):
        if key not in governance.get("flags", {}):
            continue
        val = governance["flags"][key]
        missing = governance.get("flag_missing", {}).get(key, [])
        insp[f"flag:{key}"] = {
            "title": f"标志位 · {key}", "subtitle": "governance.flags（2026-12-08 新口径）",
            "fields": [["值", "true" if val else "false"],
                       ["定义", governance.get("flag_definitions", {}).get(key, "")],
                       ["规则来源", governance.get("flag_rule_source", "")]],
            "evidence": [],
            "note": "缺什么（flag_missing）：\n" + "\n".join(f"· {m}" for m in missing),
            "screenshot": "",
        }
    for i, ex in enumerate(governance.get("external_evidence", [])):
        insp[f"ext:{i}"] = {
            "title": ex.get("item"), "subtitle": f"外部证据 · have={'true' if ex.get('have') else 'false'}",
            "fields": [["have", "true" if ex.get("have") else "false"]],
            "evidence": [], "note": ex.get("note", ""), "screenshot": "",
        }
    for i, d in enumerate(governance.get("drift", [])):
        insp[f"drift:{i}"] = {
            "title": d.get("item"), "subtitle": "漂移表",
            "fields": [["from", d.get("from")], ["to", d.get("to")], ["status", d.get("status")], ["source", d.get("source")]],
            "evidence": [], "note": "", "screenshot": "",
        }
    insp["cold"] = {
        "title": "冷启动 R1-R4", "subtitle": "governance.cold_start",
        "fields": [["通过", f"{governance['cold_start']['passed']}/{governance['cold_start']['total_phases']}"],
                  ["第一个外部 BLOCKED", governance["cold_start"].get("first_blocked")],
                  ["source", governance["cold_start"].get("source")]],
        "evidence": [], "note": governance["cold_start"].get("note", ""), "screenshot": "",
    }
    for seg in chain["segments"]:
        insp[f"chain:{seg['id']}"] = {
            "title": seg["name"], "subtitle": f"链路分段 · {seg['id']} · 权重 {seg['weight']}",
            "fields": [
                ["分数", seg["score"]], ["权重", seg["weight"]], ["verdict", seg.get("verdict")],
                ["输入", seg.get("input")], ["输出", seg.get("output")],
                ["来源", seg.get("source")], ["as_of", seg.get("as_of")], ["tier", seg.get("tier")],
            ],
            "evidence": list(seg.get("evidence") or []), "note": seg.get("note") or seg.get("formula") or "",
            "screenshot": "",
        }
    for i, b in enumerate(contract.get("blockers", [])):
        insp[f"bcontract:{i}"] = {
            "title": b.get("id"), "subtitle": "契约卡点 · contract.blockers",
            "fields": [["detail", b.get("detail")], ["needs", b.get("needs")]],
            "evidence": [], "note": "", "screenshot": "",
        }
    for i, b in enumerate(governance.get("blockers", [])):
        insp[f"bgov:{i}"] = {
            "title": f"治理卡点 {i + 1}", "subtitle": "governance.blockers",
            "fields": [["内容", b]], "evidence": [], "note": "", "screenshot": "",
        }
    for i, b in enumerate(state_blockers):
        insp[f"bstate:{i}"] = {
            "title": f"STATE 卡点 {i + 1}", "subtitle": "STATE.json blockers（只读，生成时读取）",
            "fields": [["内容", b]], "evidence": ["../../STATE.json"], "note": "", "screenshot": "",
        }
    for i, c in enumerate(pulse.get("commits", [])):
        insp[f"commit:{c['sha']}"] = {
            "title": c.get("subject"), "subtitle": f"commit · {c['sha'][:7]} · {c.get('date')}",
            "fields": [
                ["作者", c.get("author")], ["方向", c.get("direction")], ["type", c.get("type")],
                ["scope", c.get("scope")], ["模块", ", ".join(c.get("modules") or [])], ["文件数", c.get("files")],
            ],
            "evidence": [], "note": "", "screenshot": "",
        }
    for i, u in enumerate(pulse.get("uncommitted", [])):
        insp[f"uc:{u['path']}"] = {
            "title": u["path"], "subtitle": f"未提交 · {u.get('status')} · {u.get('module')}",
            "fields": [["status", u.get("status")], ["xy", u.get("xy")], ["staged", str(u.get("staged"))], ["模块", u.get("module")]],
            "evidence": [], "note": "生成器不执行 git add/commit；入库/丢弃/归档由人决定。", "screenshot": "",
        }
    for nb in contract.get("next_batch", []):
        insp[f"next:{nb['id']}"] = {
            "title": f"下一批 · {nb['id']}", "subtitle": "contract.next_batch",
            "fields": [["why", nb.get("why")]], "evidence": [], "note": "", "screenshot": "",
        }
    return insp


# ---------------------------------------------------------------- CSS
CSS = r"""
:root{
  --bg:#f3f6f9; --panel:#ffffff; --panel-2:#f8fafc; --ink:#16202b; --muted:#5d6b7a; --line:#dce3ea;
  --accent:#1f5fa8; --accent-soft:#e8f1fa; --ok:#1a7f4b; --ok-soft:#e6f5ec; --warn:#9a6a00; --warn-soft:#fdf3dc;
  --bad:#b42318; --bad-soft:#fdeceb; --ghost:#7c8794; --ghost-soft:#eef1f4;
  --serif:"Songti SC","STSong","SimSun","Noto Serif CJK SC",serif;
  --sans:"PingFang SC","Microsoft YaHei","Segoe UI",system-ui,-apple-system,sans-serif;
  --mono:"Cascadia Code","Consolas","JetBrains Mono","Courier New",monospace;
  --font-head:var(--serif); --font-body:var(--sans);
  --radius:10px; --gap:14px; --shadow:0 1px 3px rgba(20,40,60,.08);
}
html[data-font="sans"]{--font-head:var(--sans);--font-body:var(--sans)}
html[data-font="song"]{--font-head:var(--serif);--font-body:var(--serif)}
html[data-font="mono"]{--font-head:var(--mono);--font-body:var(--mono)}
*{box-sizing:border-box}
html,body{margin:0;padding:0}
body{font-family:var(--font-body);background:var(--bg);color:var(--ink);font-size:14px;line-height:1.55}
h1,h2,h3,h4{font-family:var(--font-head);margin:0 0 8px;font-weight:700}
h2{font-size:19px} h3{font-size:15px}
a{color:var(--accent);text-decoration:none}
button{font-family:inherit;font-size:13px;cursor:pointer}
.muted{color:var(--muted)} .mono{font-family:var(--mono);font-size:12px}
.tag{display:inline-block;padding:1px 8px;border-radius:999px;font-size:11px;background:var(--accent-soft);color:var(--accent);white-space:nowrap}
.tag.ok{background:var(--ok-soft);color:var(--ok)} .tag.warn{background:var(--warn-soft);color:var(--warn)}
.tag.bad{background:var(--bad-soft);color:var(--bad)} .tag.ghost{background:var(--ghost-soft);color:var(--ghost)}
.tag.nm{background:#efe9fb;color:#5b3fa8}
/* layout */
.sidenav{position:fixed;left:0;top:0;bottom:0;width:218px;background:var(--panel);border-right:1px solid var(--line);padding:14px 10px;z-index:40;display:flex;flex-direction:column;gap:4px}
.sidenav .brand{font-family:var(--font-head);font-weight:700;font-size:15px;padding:6px 8px 12px;border-bottom:1px solid var(--line);margin-bottom:8px}
.sidenav .brand small{display:block;font-family:var(--font-body);font-weight:400;color:var(--muted);font-size:11px;margin-top:2px}
.sidenav a{display:flex;gap:8px;align-items:center;padding:9px 10px;border-radius:8px;color:var(--ink);font-size:13.5px}
.sidenav a .n{font-family:var(--mono);color:var(--muted);font-size:11px;width:18px}
.sidenav a:hover{background:var(--panel-2)}
.sidenav a.active{background:var(--accent-soft);color:var(--accent);font-weight:700}
.sidenav .navfoot{margin-top:auto;padding:10px 8px 0;border-top:1px solid var(--line);font-size:11px;color:var(--muted);line-height:1.6}
.rightcol{margin-left:218px;min-width:0;display:flex;flex-direction:column;min-height:100vh}
.topbar{position:sticky;top:0;z-index:30;background:var(--panel);border-bottom:1px solid var(--line);display:flex;align-items:center;gap:14px;padding:8px 18px;flex-wrap:wrap}
.topbar .tb-title{font-family:var(--font-head);font-weight:700;font-size:14px;white-space:nowrap}
.topbar .tb-meta{display:flex;gap:12px;flex-wrap:wrap;font-size:11.5px;color:var(--muted);flex:1;min-width:280px}
.topbar .tb-meta b{color:var(--ink);font-family:var(--mono);font-weight:600}
.fontswitch{display:flex;gap:4px;background:var(--panel-2);border:1px solid var(--line);border-radius:8px;padding:2px}
.fontswitch button{border:0;background:transparent;padding:4px 8px;border-radius:6px;color:var(--muted);font-size:11.5px}
.fontswitch button.active{background:var(--accent);color:#fff}
main{padding:18px 22px 90px;flex:1}
.view{display:none;animation:fade .15s ease}
.view.active{display:block}
@keyframes fade{from{opacity:.4}to{opacity:1}}
.section-head{display:flex;align-items:baseline;gap:12px;margin:6px 0 14px;flex-wrap:wrap}
.section-head .hint{color:var(--muted);font-size:12px}
.panel{background:var(--panel);border:1px solid var(--line);border-radius:var(--radius);padding:14px 16px;margin-bottom:var(--gap);box-shadow:var(--shadow)}
.panel h3{margin-bottom:10px}
.grid{display:grid;gap:var(--gap)}
.blocker-grid{grid-template-columns:repeat(auto-fit,minmax(280px,1fr))}
.kpi-grid{grid-template-columns:repeat(auto-fit,minmax(190px,1fr))}
.kpi{background:var(--panel);border:1px solid var(--line);border-radius:var(--radius);padding:13px 15px;box-shadow:var(--shadow);cursor:pointer;text-align:left;width:100%;min-width:0;overflow:hidden}
.kpi:hover{border-color:var(--accent)}
.kpi .k-label{font-size:12px;color:var(--muted);display:flex;justify-content:space-between;gap:8px;overflow-wrap:anywhere}
.kpi .k-value{font-family:var(--font-head);font-size:28px;font-weight:700;margin:4px 0 2px;line-height:1.1}
.kpi .k-sub{font-size:11.5px;color:var(--muted);line-height:1.5;overflow-wrap:anywhere;word-break:break-word}
.kpi.nm-card{border-style:dashed;border-color:#b9a8e8;background:#faf8ff}
.kpi.nm-card .k-value{font-size:20px;color:#5b3fa8}
.k-diag{margin-top:6px;padding-top:6px;border-top:1px dashed var(--line);font-size:11px;color:var(--muted)}
.ruler-factors{margin-top:9px;display:grid;gap:5px;text-align:left}
.rf-row{display:grid;grid-template-columns:86px 104px 1fr;gap:8px;align-items:baseline;font-size:11.5px}
.rf-k{font-family:var(--mono);color:var(--accent);font-weight:700}
.rf-v{font-family:var(--font-head);font-weight:700}
.rf-n{color:var(--muted);line-height:1.45}
.rf-foot{margin-top:4px;padding-top:6px;border-top:1px dashed var(--line);font-size:11.5px;color:var(--muted)}
.g3tags{display:flex;flex-wrap:wrap;gap:4px}
.g3tag{font-size:10.5px}
.flagmissing{margin:6px 0 0;padding-left:16px;font-size:11.5px;color:var(--muted);line-height:1.55}
.flagmissing li{list-style:disc}
.in-note{white-space:pre-line}
/* stage band */
.stageband{display:flex;gap:10px;flex-wrap:wrap}
.stage-chip{flex:1;min-width:120px;background:var(--panel-2);border:1px solid var(--line);border-radius:8px;padding:10px 12px}
.stage-chip .s-g{font-family:var(--mono);font-weight:700;color:var(--accent)}
.stage-chip .s-n{font-size:22px;font-weight:700;font-family:var(--font-head)}
.stage-chip.zero{opacity:.62}
/* lists */
.clean{list-style:none;margin:0;padding:0}
.clean li{padding:8px 10px;border-bottom:1px dashed var(--line);cursor:pointer;border-radius:6px}
.clean li:hover{background:var(--panel-2)}
.clean li:last-child{border-bottom:0}
.rowline{display:flex;gap:10px;align-items:baseline;flex-wrap:wrap}
.rowline .rid{font-family:var(--mono);font-size:12px;color:var(--accent);min-width:96px}
.rowline .rtext{flex:1;min-width:200px}
.src{font-family:var(--mono);font-size:11px;color:var(--muted);word-break:break-all}
/* tables */
table{width:100%;border-collapse:collapse;font-size:12.5px}
th,td{text-align:left;padding:8px 9px;border-bottom:1px solid var(--line);vertical-align:top}
th{background:var(--panel-2);color:var(--muted);font-weight:600;font-size:11.5px;white-space:nowrap;position:sticky;top:0}
tbody tr{cursor:pointer}
tbody tr:hover{background:var(--accent-soft)}
td .mono{font-size:11.5px}
.dot{display:inline-block;width:20px;height:20px;line-height:20px;text-align:center;border-radius:50%;font-size:10px;font-family:var(--mono);margin-right:3px}
.dot.on{background:var(--ok);color:#fff}
.dot.off{background:var(--ghost-soft);color:var(--ghost);border:1px solid var(--line)}
/* filters */
.filterbar{display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-bottom:12px}
.filterbar button{border:1px solid var(--line);background:var(--panel);border-radius:999px;padding:5px 12px;color:var(--muted)}
.filterbar button.active{background:var(--accent);border-color:var(--accent);color:#fff}
.filterbar select,.filterbar input{padding:6px 9px;border:1px solid var(--line);border-radius:8px;font-family:inherit;font-size:12.5px;background:var(--panel);color:var(--ink)}
.filterbar input[type=search]{min-width:200px}
/* wall */
.wall{display:grid;grid-template-columns:repeat(auto-fill,minmax(158px,1fr));gap:12px}
.tile{text-align:left;border:1px solid var(--line);border-radius:var(--radius);background:var(--panel);padding:0;overflow:hidden;cursor:pointer;display:flex;flex-direction:column;box-shadow:var(--shadow);min-height:150px}
.tile:hover{border-color:var(--accent)}
.tile-img{width:100%;height:96px;object-fit:cover;object-position:top;border-bottom:1px solid var(--line);display:block;background:var(--panel-2)}
.tile-design{height:96px;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px;background:repeating-linear-gradient(45deg,var(--panel-2),var(--panel-2) 8px,#eef2f6 8px,#eef2f6 16px);color:var(--warn);border-bottom:1px solid var(--line)}
.tile-design span{font-family:var(--mono);font-weight:700;font-size:12px;letter-spacing:.5px}
.tile-design small{font-size:10.5px;color:var(--muted);padding:0 8px;text-align:center}
.tile .tile-id{font-family:var(--mono);font-size:10.5px;color:var(--muted);padding:7px 10px 0}
.tile .tile-name{font-size:12.5px;font-weight:600;padding:2px 10px 6px;flex:1}
.tile .tile-tag{font-size:10px;padding:5px 10px 8px;color:var(--muted)}
.tile-ghost{background:#f8f2e4;border-style:dashed;border-color:#d9c9a0}
.tile-ghost .tile-tag{color:#8a6d1f;font-family:var(--mono)}
.tile-deprecated{opacity:.62;background:var(--panel-2)}
.tile-deprecated .tile-name{text-decoration:line-through}
.tile-deprecated .tile-tag{color:var(--bad);font-family:var(--mono)}
/* gov / chain */
.subgrid{display:grid;grid-template-columns:repeat(auto-fit,minmax(250px,1fr));gap:var(--gap)}
.subcard{background:var(--panel);border:1px solid var(--line);border-radius:var(--radius);padding:13px 15px;cursor:pointer;box-shadow:var(--shadow)}
.subcard:hover{border-color:var(--accent)}
.subcard .sc-head{display:flex;justify-content:space-between;align-items:baseline;gap:8px}
.subcard .sc-score{font-family:var(--font-head);font-size:24px;font-weight:700;color:var(--accent)}
.subcard .sc-formula{font-size:11.5px;color:var(--muted);margin:6px 0;line-height:1.55}
.subcard .sc-meta{font-size:11px;color:var(--muted);display:flex;gap:8px;flex-wrap:wrap}
.flagrow{display:grid;grid-template-columns:repeat(auto-fit,minmax(230px,1fr));gap:12px}
.flagcard{border:1px solid var(--line);border-radius:var(--radius);padding:12px 14px;background:var(--panel)}
.flagcard .f-val{font-family:var(--font-head);font-size:18px;font-weight:700;margin:4px 0}
.flagcard.no .f-val{color:var(--bad)} .flagcard.yes .f-val{color:var(--ok)}
.chainseg{display:grid;grid-template-columns:52px 1fr auto;gap:12px;align-items:start;background:var(--panel);border:1px solid var(--line);border-radius:var(--radius);padding:13px 15px;margin-bottom:10px;cursor:pointer;box-shadow:var(--shadow)}
.chainseg:hover{border-color:var(--accent)}
.chainseg .cs-idx{font-family:var(--mono);font-size:12px;color:var(--muted);padding-top:2px}
.chainseg .cs-name{font-weight:700;font-size:14px}
.chainseg .cs-flow{font-size:12px;color:var(--muted);margin:5px 0}
.chainseg .cs-flow b{color:var(--ink);font-weight:600}
.chainseg .cs-ev{font-size:11.5px;color:var(--muted);margin-top:6px}
.chainseg .cs-score{text-align:right}
.chainseg .cs-score .v{font-family:var(--font-head);font-size:24px;font-weight:700;color:var(--accent)}
.chainseg .cs-score .w{font-size:11px;color:var(--muted);font-family:var(--mono)}
.verdictbar{position:sticky;bottom:0;background:var(--ink);color:#fff;border-radius:var(--radius);padding:13px 18px;margin-top:16px;box-shadow:0 -2px 12px rgba(0,0,0,.18);z-index:10}
.verdictbar .vb-title{font-family:var(--font-head);font-weight:700;font-size:15px;color:#ffd9a8;margin-bottom:4px}
.verdictbar .vb-body{font-size:12.5px;line-height:1.6;color:#dce3ea}
/* pulse */
.bars{display:flex;flex-direction:column;gap:7px}
.barrow{display:grid;grid-template-columns:86px 1fr 42px;gap:10px;align-items:center;font-size:12.5px}
.barrow .bar{height:14px;background:var(--panel-2);border-radius:4px;overflow:hidden;border:1px solid var(--line)}
.barrow .bar i{display:block;height:100%;background:var(--accent);border-radius:4px}
.barrow .bar i.warn{background:var(--warn)} .barrow .bar i.bad{background:var(--bad)} .barrow .bar i.ok{background:var(--ok)}
.barrow .bn{font-family:var(--mono);text-align:right;font-weight:700}
.modchips{display:flex;flex-wrap:wrap;gap:7px}
.modchip{background:var(--panel-2);border:1px solid var(--line);border-radius:999px;padding:4px 11px;font-size:12px;cursor:pointer}
.modchip b{font-family:var(--mono);color:var(--accent)}
details{border:1px solid var(--line);border-radius:8px;padding:8px 12px;background:var(--panel-2);margin-top:10px}
details summary{cursor:pointer;font-weight:600;font-size:13px}
/* inspector */
#inspector-backdrop{position:fixed;inset:0;background:rgba(15,25,35,.35);z-index:50;opacity:0;pointer-events:none;transition:opacity .15s}
#inspector-backdrop.show{opacity:1;pointer-events:auto}
#inspector{position:fixed;top:0;right:0;bottom:0;width:400px;max-width:94vw;background:var(--panel);border-left:1px solid var(--line);z-index:60;transform:translateX(102%);transition:transform .18s ease;display:flex;flex-direction:column;box-shadow:-6px 0 24px rgba(20,40,60,.15);visibility:hidden}
#inspector.open{transform:none;visibility:visible}
#inspector .in-head{padding:15px 18px;border-bottom:1px solid var(--line);display:flex;justify-content:space-between;gap:10px;align-items:flex-start}
#inspector .in-title{font-family:var(--font-head);font-weight:700;font-size:16px;line-height:1.4}
#inspector .in-sub{font-size:11.5px;color:var(--muted);font-family:var(--mono);margin-top:3px}
#inspector .in-close{border:0;background:var(--panel-2);border-radius:8px;width:30px;height:30px;font-size:15px;color:var(--muted)}
#inspector .in-body{padding:14px 18px;overflow-y:auto;flex:1}
#inspector dl{margin:0 0 12px}
#inspector dt{font-size:11px;color:var(--muted);margin-top:9px}
#inspector dd{margin:2px 0 0;font-size:12.5px;word-break:break-word}
#inspector .in-note{background:var(--panel-2);border-left:3px solid var(--accent);padding:9px 12px;border-radius:0 8px 8px 0;font-size:12.5px;margin:10px 0;white-space:pre-wrap}
#inspector ul.ev{margin:6px 0 0;padding-left:18px;font-size:12px}
#inspector ul.ev li{margin-bottom:5px;word-break:break-all}
#inspector img.in-shot{width:100%;border:1px solid var(--line);border-radius:8px;margin:8px 0}
.in-empty{color:var(--muted);font-size:12.5px}
/* mobile */
@media (max-width:860px){
  html,body{max-width:100%;overflow-x:clip}
  .rightcol{margin-left:0 !important;min-width:0;max-width:100%}
  .sidenav{position:sticky;top:0;width:100%;max-width:100%;min-width:0;height:auto;flex-direction:row;flex-wrap:nowrap;overflow-x:auto;overscroll-behavior-x:contain;padding:6px 8px;gap:6px;border-right:0;border-bottom:1px solid var(--line)}
  .sidenav .brand{flex:0 0 auto;border:0;margin:0;padding:6px 8px;white-space:nowrap}
  .sidenav .brand small{display:none}
  .sidenav a{flex:0 0 auto;white-space:nowrap;padding:7px 10px}
  .sidenav .navfoot{display:none}
  .topbar{position:static;max-width:100%;min-width:0;flex-wrap:wrap;gap:8px;padding:8px 12px}
  .topbar .tb-title{flex:1 1 auto;min-width:0;white-space:normal}
  .topbar .tb-meta{display:flex;flex:1 1 100%;min-width:0;max-width:100%;flex-wrap:wrap;gap:6px 12px;font-size:11px;overflow-wrap:anywhere}
  .fontswitch{flex:0 1 auto;min-width:0;max-width:100%;flex-wrap:wrap}
  .fontswitch button{white-space:normal}
  main{padding:12px 12px 70px;min-width:0;max-width:100%;overflow-wrap:anywhere}
  main *{overflow-wrap:anywhere}
  .panel{min-width:0;max-width:100%}
  .grid,.subgrid,.flagrow{min-width:0;max-width:100%}
  .kpi-grid{grid-template-columns:repeat(2,minmax(0,1fr))}
  .kpi{min-width:0;max-width:100%}
  .kpi .k-value{font-size:22px}
  .rf-row{grid-template-columns:72px 92px 1fr;gap:6px}
  .stageband{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));min-width:0}
  .stage-chip{min-width:0;max-width:100%}
  .blocker-grid{grid-template-columns:1fr !important}
  .subgrid{grid-template-columns:1fr}
  .wall{grid-template-columns:repeat(3,minmax(0,1fr));gap:8px}
  .tile{min-width:0;min-height:120px}
  .tile-img,.tile-design{height:70px}
  .chainseg{grid-template-columns:34px minmax(0,1fr);min-width:0}
  .chainseg>div{min-width:0}
  .chainseg .cs-score{grid-column:2;text-align:left}
  .barrow{grid-template-columns:64px minmax(0,1fr) 38px}
  .bar{min-width:0}
  table{display:block;width:100%;max-width:100%}
  table,thead,tbody,th,td,tr{display:block}
  thead{display:none}
  tr{border:1px solid var(--line);border-radius:8px;margin-bottom:10px;padding:4px 6px;background:var(--panel)}
  td{border-bottom:1px dashed var(--line);display:flex;justify-content:space-between;gap:14px;padding:7px 8px;word-break:break-word;min-width:0}
  td::before{content:attr(data-label);color:var(--muted);font-size:11px;white-space:nowrap}
  td .mono{word-break:break-all}
  td:last-child{border-bottom:0}
  .tag{white-space:normal;overflow-wrap:anywhere}
  [style*="overflow-x:auto"]{max-width:100%}
  #inspector{width:100%;max-width:100%}
}
"""

# ---------------------------------------------------------------- JS
JS = r"""
(function(){
  "use strict";
  var ROUTES=["board","prototypes","contract","governance","chain","pulse"];
  var INSPECT={};
  try{ INSPECT=JSON.parse(document.getElementById("inspect-data").textContent); }catch(e){ INSPECT={}; }

  /* hash 路由 */
  function route(){
    var h=(location.hash||"#board").replace(/^#/,"");
    if(ROUTES.indexOf(h)<0) h="board";
    ROUTES.forEach(function(r){
      var v=document.getElementById("view-"+r);
      if(v) v.classList.toggle("active", r===h);
      var a=document.querySelector('[data-route="'+r+'"]');
      if(a) a.classList.toggle("active", r===h);
    });
    window.scrollTo(0,0);
  }
  window.addEventListener("hashchange",route);

  /* 字体四档 */
  var FONTS=["song-head","sans","song","mono"];
  function applyFont(f){
    if(FONTS.indexOf(f)<0) f="song-head";
    document.documentElement.setAttribute("data-font",f);
    document.querySelectorAll("[data-font]").forEach(function(b){
      b.classList.toggle("active", b.getAttribute("data-font")===f);
    });
    try{ localStorage.setItem("atb-font",f); }catch(e){}
  }
  document.querySelectorAll("[data-font]").forEach(function(b){
    b.addEventListener("click",function(){ applyFont(b.getAttribute("data-font")); });
  });
  var saved="song-head";
  try{ saved=localStorage.getItem("atb-font")||"song-head"; }catch(e){}
  applyFont(saved);

  /* inspector */
  var panel=document.getElementById("inspector"), backdrop=document.getElementById("inspector-backdrop");
  function esc(s){ return String(s==null?"":s).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c];}); }
  function openInspect(key){
    var d=INSPECT[key];
    if(!d){ return; }
    var html='<div class="in-head"><div><div class="in-title">'+esc(d.title)+'</div>'+
      '<div class="in-sub">'+esc(d.subtitle||"")+'</div></div>'+
      '<button class="in-close" id="in-close" aria-label="关闭">×</button></div><div class="in-body">';
    if(d.fields && d.fields.length){
      html+="<dl>";
      d.fields.forEach(function(f){ html+="<dt>"+esc(f[0])+"</dt><dd>"+esc(f[1])+"</dd>"; });
      html+="</dl>";
    }
    if(d.screenshot){ html+='<img class="in-shot" src="'+esc(d.screenshot)+'" alt="证据截图" loading="lazy">'; }
    if(d.note){ html+='<div class="in-note">'+esc(d.note)+"</div>"; }
    if(d.evidence && d.evidence.length){
      html+='<h3>证据目录</h3><ul class="ev">';
      d.evidence.forEach(function(x){ html+="<li>"+esc(x)+"</li>"; });
      html+="</ul>";
    }
    if(!d.fields.length && !(d.evidence&&d.evidence.length) && !d.note && !d.screenshot){
      html+='<p class="in-empty">无更多登记字段。</p>';
    }
    html+="</div>";
    panel.innerHTML=html;
    panel.classList.add("open"); backdrop.classList.add("show");
    var c=document.getElementById("in-close"); if(c) c.addEventListener("click",closeInspect);
  }
  function closeInspect(){ panel.classList.remove("open"); backdrop.classList.remove("show"); }
  backdrop.addEventListener("click",closeInspect);
  document.addEventListener("keydown",function(e){ if(e.key==="Escape") closeInspect(); });
  document.addEventListener("click",function(e){
    var el=e.target.closest("[data-inspect]");
    if(el){ openInspect(el.getAttribute("data-inspect")); }
  });

  /* 原型墙过滤 */
  document.querySelectorAll("[data-wall-filter]").forEach(function(btn){
    btn.addEventListener("click",function(){
      var f=btn.getAttribute("data-wall-filter");
      document.querySelectorAll("[data-wall-filter]").forEach(function(b){b.classList.remove("active");});
      btn.classList.add("active");
      document.querySelectorAll(".tile[data-tile='surface']").forEach(function(t){
        var show=true;
        if(f==="all") show=true;
        else if(f==="uncovered") show=t.getAttribute("data-status")==="uncovered";
        else if(f==="missing") show=t.getAttribute("data-status")==="no_prototype";
        else if(f==="deprecated") show=t.getAttribute("data-status")==="deprecated";
        else show=t.getAttribute("data-kind")===f;
        t.style.display=show?"":"none";
      });
    });
  });

  /* 看板 63 面账本过滤 */
  var lk=document.getElementById("ledger-kind"), ls=document.getElementById("ledger-status"), lq=document.getElementById("ledger-search");
  function applyLedger(){
    var k=lk?lk.value:"", st=ls?ls.value:"", q=(lq?lq.value:"").trim().toLowerCase();
    document.querySelectorAll("#ledger-body tr").forEach(function(tr){
      var okK=!k || tr.getAttribute("data-kind")===k;
      var okS=!st || tr.getAttribute("data-status")===st;
      var okQ=!q || tr.textContent.toLowerCase().indexOf(q)>=0;
      tr.style.display=(okK&&okS&&okQ)?"":"none";
    });
  }
  [lk,ls].forEach(function(x){ if(x) x.addEventListener("change",applyLedger); });
  if(lq) lq.addEventListener("input",applyLedger);

  /* 契约 G 门过滤 */
  document.querySelectorAll("[data-gate-filter]").forEach(function(btn){
    btn.addEventListener("click",function(){
      var g=btn.getAttribute("data-gate-filter");
      document.querySelectorAll("[data-gate-filter]").forEach(function(b){b.classList.remove("active");});
      btn.classList.add("active");
      document.querySelectorAll("#contract-body tr").forEach(function(tr){
        var show=(g==="all") || (tr.getAttribute("data-gates")||"").indexOf(g)>=0;
        tr.style.display=show?"":"none";
      });
    });
  });

  route();
})();
"""


# ---------------------------------------------------------------- 视图构建
def view_board(d, state_blockers):
    s, c, g, ch, p = d["surfaces"], d["contract"], d["governance"], d["chain"], d["pulse"]
    den = s["denominator"]
    t = c["totals"]
    state_cells = t.get("coverage_state_cells", "16/450")
    state_ratio = t.get("coverage_state_cells_ratio") or 0
    anchor_diag = pct(t["coverage_ratio_contracted_surfaces"])
    struct_pct = round(t["bound"] / t["anchors"] * 100) if t.get("anchors") else None
    pix_thr = (c.get("rules", {}).get("pixel", {}) or {}).get("threshold")
    kpis = [
        ("surface-cover", f"{den['by_state']['measured']}/{den['total']}", "面覆盖（measured 状态计数）",
         f"分母 {den['total']}=measured {den['by_state']['measured']}+no_prototype {den['by_state']['no_prototype']}+deprecated {den['by_state']['deprecated']}；measured=两面都存在且经审计，不是完成度分数。"),
        ("contract-cover", f"{t['surfaces']}/{den['total']}", "契约覆盖（有账面）",
         f"contract.totals.surfaces={t['surfaces']} 面有契约行；accepted={t['accepted']}，有账面 ≠ 已验收。"),
        ("state-cell-cover", state_cells, "状态格覆盖（账本分母＝锚点×声明状态）",
         f"{state_ratio * 100:.1f}%；分母 18 锚点×25 声明状态=450 格，未跑状态计入分母、标 NOT MEASURED，不缩分母。"
         f"诊断列：锚点并集 {anchor_diag}（11/18，仅 home/tasks 两面，可见态覆盖，不替代账本分母）。"),
        ("gov", str(g["composite"]["score"]), "治理复合分（审计打分）",
         "四子项等权 0.25；本轮盘点员按显式公式打分，非项目自报；不可与冲刺卡 87.0 直接比较。"),
        ("chain", str(ch["total"]["score"]), "全链路加权分",
         "7 段权重和 1.00；总分不等于可交付，见 #chain 底部判词。"),
        ("ruler", "NOT MEASURED", "原型保真 RULER（四因子，总分不合成）",
         f"structure {struct_pct}（{t['bound']}/{t['anchors']} 锚点绑定，仅 {t.get('machine_contracts', 2)}/{den['total']} 面有机器契约）· "
         f"pixel NOT MEASURED（provisional SSIM {pix_thr} 未校准）· coverage {state_ratio * 100:.1f}%（{state_cells}）· "
         "assets PARTIAL（2/4 子项）；闸门未过，总分 NOT MEASURED。来源 design/final/contract/RULER.md。"),
    ]
    ruler_extra = (
        '<div class="ruler-factors">'
        f'<div class="rf-row"><span class="rf-k">structure</span><span class="rf-v">{struct_pct}</span>'
        f'<span class="rf-n">{t["bound"]}/{t["anchors"]} 锚点已绑定；仅 {t.get("machine_contracts", 2)}/{den["total"]} 面有机器契约，面级覆盖不足，不进总分</span></div>'
        '<div class="rf-row"><span class="rf-k">pixel</span><span class="rf-v">NOT MEASURED</span>'
        f'<span class="rf-n">provisional SSIM {pix_thr} 未校准；校准前不写分数、不产生 accepted</span></div>'
        f'<div class="rf-row"><span class="rf-k">coverage</span><span class="rf-v">{state_ratio * 100:.1f}%</span>'
        f'<span class="rf-n">{state_cells} 状态格；分母＝锚点×声明状态，未跑状态不缩分母</span></div>'
        '<div class="rf-row"><span class="rf-k">assets</span><span class="rf-v">PARTIAL</span>'
        '<span class="rf-n">2/4 子项（icon_map/motion 有数；token/font 未算），因子不参与总分</span></div>'
        '<div class="rf-foot">总分 <b>NOT MEASURED</b>：pixel 未转正 + 面级覆盖 &lt;90%；公式来源 design/final/contract/RULER.md</div>'
        '</div>'
    )
    cards = []
    for key, val, label, sub in kpis:
        nm = " nm-card" if key == "ruler" else ""
        extra = ruler_extra if key == "ruler" else ""
        cards.append(
            f'<button class="kpi{nm}" data-kpi="{key}" data-expect="{e(val)}" data-inspect="kpi:{key}">'
            f'<div class="k-label"><span>{e(label)}</span></div>'
            f'<div class="k-value">{e(val)}</div><div class="k-sub">{e(sub)}</div>{extra}</button>'
        )
    kpi_html = f'<div class="grid kpi-grid">{"".join(cards)}</div>'

    # G1-G5 阶段带（分母 63 口径）
    band = ['<div class="stageband">']
    for gk in GATES:
        n = t.get(gk, 0)
        zero = " zero" if n == 0 else ""
        band.append(
            f'<div class="stage-chip{zero}"><div class="s-g">{gk}</div>'
            f'<div class="s-n">{n}<span class="muted" style="font-size:12px">/{t["surfaces"]} 契约面</span></div>'
            f'<div class="muted" style="font-size:11px">G 门仅在 {t["surfaces"]} 面契约账内计数；全 {den["total"]} 面中其余 {den["total"] - t["surfaces"]} 面无契约行（NOT MEASURED，不是 0）</div></div>'
        )
    band.append("</div>")
    band_html = "".join(band)

    # G3 已绑定路由摘要（数据驱动，不硬编码 home/tasks）
    g3_bound_routes = "、".join(
        f"{r['id']} {r.get('bound')}/{r.get('anchors')}"
        for r in c["rows"] if (r.get("g3") or {}).get("status") == "BOUND"
    )
    g3_n = t.get("G3", 0)

    # TASK 卡进度面板（refresh.py 从 TASKS/*.md 派生；用于一键刷新与模拟改动验证）
    tc = c.get("task_cards") or {}
    if tc:
        tc_rows = "".join(
            f'<tr data-task-card="{e(card["id"])}">'
            f'<td data-label="卡"><span class="mono">{e(card["id"])}</span></td>'
            f'<td data-label="状态"><span class="tag {"ok" if card["status"] == "done" else "warn" if card["status"] == "doing" else "ghost"}">{e(card["status"])}</span></td>'
            f'<td data-label="checkbox">{card["checked"]}/{card["checked"] + card["unchecked"]}</td>'
            f'<td data-label="文件" class="mono">{e(card["path"])}</td></tr>'
            for card in tc.get("cards", [])
        )
        task_cards_html = (
            f'<div class="panel" id="task-cards-panel" data-task-cards="{tc.get("total", 0)}" '
            f'data-task-done="{tc.get("done", 0)}" data-task-doing="{tc.get("doing", 0)}" '
            f'data-task-todo="{tc.get("todo", 0)}" data-task-blocked="{tc.get("blocked", 0)}" '
            f'data-task-checked="{tc.get("checked", 0)}" data-task-unchecked="{tc.get("unchecked", 0)}">'
            f'<h3>TASK 卡进度 · refresh.py 从 TASKS/*.md 派生（{tc.get("total", 0)} 张）</h3>'
            f'<p class="muted" style="font-size:11.5px;margin:0 0 8px">done {tc.get("done", 0)} / doing {tc.get("doing", 0)} / '
            f'todo {tc.get("todo", 0)} / blocked {tc.get("blocked", 0)}；checkbox 已勾 {tc.get("checked", 0)} / 未勾 {tc.get("unchecked", 0)}。'
            f'改 TASK 卡状态行或 checkbox 后跑 <span class="mono">python tools/board/refresh.py</span> 即刷新本面板。</p>'
            f'<div style="overflow-x:auto"><table><thead><tr><th>卡</th><th>状态</th><th>checkbox</th><th>文件</th></tr></thead>'
            f'<tbody>{tc_rows}</tbody></table></div></div>'
        )
    else:
        task_cards_html = ""

    # 下一批
    nb = ['<div class="clean">']
    for item in c.get("next_batch", []):
        nb.append(
            f'<li data-inspect="next:{e(item["id"])}"><div class="rowline">'
            f'<span class="rid">{e(item["id"])}</span><span class="rtext">{e(item["why"])}</span>'
            f'<span class="tag">next_batch</span></div></li>'
        )
    nb.append("</div>")
    next_html = "".join(nb)

    # 卡点
    blocks = ['<div class="grid blocker-grid">']
    blocks.append('<div class="panel"><h3>契约卡点 · contract.blockers（%d）</h3><ul class="clean">' % len(c.get("blockers", [])))
    for i, b in enumerate(c.get("blockers", [])):
        blocks.append(f'<li data-inspect="bcontract:{i}"><div class="rowline"><span class="rid">{e(b["id"])}</span>'
                      f'<span class="rtext">{e(b["detail"])}</span></div></li>')
    blocks.append("</ul></div>")
    blocks.append('<div class="panel"><h3>治理卡点 · governance.blockers（%d）</h3><ul class="clean">' % len(g.get("blockers", [])))
    for i, b in enumerate(g.get("blockers", [])):
        blocks.append(f'<li data-inspect="bgov:{i}"><div class="rowline"><span class="rtext">{e(b)}</span></div></li>')
    blocks.append("</ul></div>")
    blocks.append(f'<div class="panel"><h3>STATE 卡点 · STATE.json blockers（{len(state_blockers)}，只读）</h3><ul class="clean">')
    for i, b in enumerate(state_blockers):
        blocks.append(f'<li data-inspect="bstate:{i}"><div class="rowline"><span class="rtext">{e(b)}</span></div></li>')
    blocks.append("</ul></div></div>")
    blockers_html = "".join(blocks)

    # 最近提交 8 条
    commits = p.get("commits", [])[:8]
    cl = ['<table><thead><tr><th data-label="SHA">SHA</th><th data-label="日期">日期</th><th data-label="方向">方向</th><th data-label="提交">提交</th></tr></thead><tbody>']
    for cm in commits:
        cl.append(
            f'<tr data-inspect="commit:{e(cm["sha"])}"><td data-label="SHA"><span class="mono">{e(cm["sha"][:7])}</span></td>'
            f'<td data-label="日期">{e(cm["date"])}</td><td data-label="方向"><span class="tag">{e(cm.get("direction"))}</span></td>'
            f'<td data-label="提交">{e(cm["subject"])}</td></tr>'
        )
    cl.append("</tbody></table>")
    commits_html = "".join(cl)

    # 63 面账本
    kind_opts = "".join(f'<option value="{k}">{KIND_LABEL.get(k, k)}（{den["by_kind"].get(k, 0)}）</option>'
                        for k in ["page", "dialog", "sheet", "system"])
    status_opts = "".join(
        f'<option value="{k}">{k}（{den["by_state"].get(k, 0)}）</option>'
        for k in ["measured", "no_prototype", "deprecated", "uncovered"]
    )
    rows = []
    for sfc in s["surfaces"]:
        rows.append(
            f'<tr data-inspect="surface:{e(sfc["id"])}" data-kind="{e(sfc["kind"])}" data-status="{e(sfc["status_class"])}">'
            f'<td data-label="ID"><span class="mono">{e(sfc["id"])}</span></td>'
            f'<td data-label="名称">{e(sfc["name"])}</td>'
            f'<td data-label="类型">{KIND_LABEL.get(sfc["kind"], sfc["kind"])}</td>'
            f'<td data-label="阶段"><span class="tag">{e(sfc["stage"])}</span></td>'
            f'<td data-label="状态"><span class="tag {"ok" if sfc["status_class"]=="measured" else "warn" if sfc["status_class"]=="no_prototype" else "ghost"}">{e(sfc["status_class"])}</span></td>'
            f'<td data-label="accepted">{"true" if sfc["accepted"] else "false"}</td>'
            f'<td data-label="证据数">{len(sfc.get("evidence") or [])}</td></tr>'
        )
    ledger_html = (
        '<div class="filterbar">'
        f'<select id="ledger-kind" aria-label="按类型过滤"><option value="">全部类型</option>{kind_opts}</select>'
        f'<select id="ledger-status" aria-label="按状态过滤"><option value="">全部状态</option>{status_opts}</select>'
        '<input id="ledger-search" type="search" placeholder="搜索 ID / 名称 / 证据…" aria-label="搜索">'
        '<span class="muted" style="font-size:11.5px">63 面逐面账本；点击行看 inspector</span></div>'
        '<table><thead><tr><th>ID</th><th>名称</th><th>类型</th><th>阶段</th><th>状态</th><th>accepted</th><th>证据</th></tr></thead>'
        f'<tbody id="ledger-body">{"".join(rows)}</tbody></table>'
    )

    return f"""
    <section class="view active" id="view-board">
      <div class="section-head"><h2>① 进度看板</h2><span class="hint">静态快照 · 数字全部来自 data/*.json，生成器不重算</span></div>
      <div class="panel">{kpi_html}</div>
      <div class="panel"><h3>G1–G5 契约阶段带（63 面总账 · 14 面契约账；G 门只在 14 面内计数）</h3>{band_html}
        <p class="muted" style="font-size:11.5px;margin:8px 0 0">G1 测量 / G2 契约 / G3 绑定 / G4 几何 / G5 验收；G 门是契约矩阵口径，与任务图 G0–G5 同名不同义。G3={g3_n}（{g3_bound_routes} 已绑定），G4/G5=0。</p></div>
      {task_cards_html}
      <div class="panel"><h3>下一批 5 面 · contract.next_batch</h3>{next_html}</div>
      <div class="panel"><h3>卡点清单（契约 + 治理 + STATE）</h3>{blockers_html}</div>
      <div class="panel"><h3>最近提交（pulse 最新 8 条；全量 77 条在 data/pulse.json）</h3>{commits_html}</div>
      <div class="panel"><h3>63 面逐面账本</h3>{ledger_html}</div>
    </section>"""


def view_prototypes(d, amap):
    s = d["surfaces"]
    den = s["denominator"]
    tiles = []
    for sfc in s["surfaces"]:
        sid = sfc["id"]
        kind, st = sfc["kind"], sfc["status_class"]
        attrs = (f'data-inspect="surface:{e(sid)}" data-kind="{e(kind)}" '
                 f'data-status="{e(st)}" data-tile="surface"')
        if st == "deprecated":
            tiles.append(
                f'<button class="tile tile-deprecated" {attrs}>'
                f'<span class="tile-id">{e(sid)}</span><span class="tile-name">{e(sfc["name"])}</span>'
                f'<span class="tile-tag">DEPRECATED · 不参与分母 · 仅存 git 历史</span></button>')
        elif st == "no_prototype":
            tiles.append(
                f'<button class="tile tile-ghost" {attrs}>'
                f'<span class="tile-id">{e(sid)}</span><span class="tile-name">{e(sfc["name"])}</span>'
                f'<span class="tile-tag">NO PROTOTYPE · 生产有入口，原型不存在</span></button>')
        else:
            if kind == "page" and sid in amap:
                visual = f'<img class="tile-img" src="{e(amap[sid])}" alt="{e(sfc["name"])} 原型预览" loading="lazy">'
                tag = '<span class="tile-tag ok">MEASURED · 14 页真图</span>'
            else:
                visual = ('<div class="tile-design"><span>DESIGN-ONLY</span>'
                          '<small>有原型面但无独立截图</small></div>')
                tag = '<span class="tile-tag ok">MEASURED · DESIGN-ONLY</span>'
            tiles.append(
                f'<button class="tile tile-measured" {attrs}>{visual}'
                f'<span class="tile-id">{e(sid)}</span><span class="tile-name">{e(sfc["name"])}</span>{tag}</button>')
    filters = [
        ("all", "全部 63"), ("page", f"页面 {den['by_kind']['page']}"),
        ("dialog", f"弹框 {den['by_kind']['dialog']}"), ("sheet", f"Sheet {den['by_kind']['sheet']}"),
        ("system", f"系统 {den['by_kind']['system']}"),
        ("uncovered", f"未覆盖 {den['by_state']['uncovered']}"),
        ("missing", f"缺原型 {den['by_state']['no_prototype']}"),
        ("deprecated", f"废弃 {den['by_state']['deprecated']}"),
    ]
    fb = "".join(f'<button data-wall-filter="{v}" class="{"active" if v=="all" else ""}">{e(label)}</button>' for v, label in filters)
    return f"""
    <section class="view" id="view-prototypes">
      <div class="section-head"><h2>② 原型全量 · 63 面墙</h2>
        <span class="hint">14 张真图来自 assets/prototypes（生成器从 design/final/previews 复制）；6 个 sheet 面 DESIGN-ONLY；41 缺原型；2 废弃不参与分母</span></div>
      <div class="panel"><div class="filterbar">{fb}</div>
        <p class="muted" style="font-size:11.5px;margin:0 0 10px">“未覆盖”对应 by_state.uncovered=0（当前无此状态面）；“缺原型”=生产有入口、原型不存在（no_prototype）。点击任意 tile 看证据。</p>
        <div class="wall">{"".join(tiles)}</div>
      </div>
    </section>"""


def _g4_summary(g4):
    """契约行 G4 单元格摘要；未测量时返回 NOT MEASURED，避免渲染 None/None。"""
    if not g4 or g4.get("numerator") is None or g4.get("states_total") is None:
        return "NOT MEASURED"
    return f'{g4.get("states_measured")}/{g4.get("states_total")} 态 · {g4.get("numerator")}/{g4.get("denominator")} 格'


def view_contract(d):
    c = d["contract"]
    t = c["totals"]
    g3_order = ["layout", "dynamic", "series", "direct", "component", "exempt"]
    g3_total = {}
    for r in c["rows"]:
        for k, v in ((r.get("g3") or {}).get("classes") or {}).items():
            g3_total[k] = g3_total.get(k, 0) + v
    g3_agg = " / ".join(f"{k} {g3_total[k]}" for k in g3_order if g3_total.get(k))
    rows = []
    for r in c["rows"]:
        g = r.get("gates") or {}
        geo = r.get("geometry") or {}
        pix = r.get("pixel") or {}
        g3 = r.get("g3") or {}
        g4 = r.get("g4") or {}
        dots = "".join(
            f'<span class="dot {"on" if g.get(gk) else "off"}" title="{gk}">{"●" if g.get(gk) else "○"}</span>'
            for gk in GATES
        )
        anchors = plain(r.get("anchors"))
        if r.get("bound") is None or r.get("anchors") is None:
            bound = '<span class="nm">NOT MEASURED</span>'
        else:
            bound = f'{e(r["bound"])}/{e(r["anchors"])}'
        cov = '<span class="nm">NOT MEASURED</span>' if r.get("coverage") is None else pct(r.get("coverage"))
        if g3.get("status") == "BOUND" and g3.get("classes"):
            cls = g3["classes"]
            tags = "".join(f'<span class="tag g3tag">{e(k)} {cls[k]}</span>' for k in g3_order if cls.get(k))
            g3_cell = (f'<div class="g3tags">{tags}</div>'
                       f'<div class="muted" style="font-size:10.5px;margin-top:3px">{e(g3.get("status"))} · '
                       f'exempt {g3.get("exempt", 0)} / unknown {g3.get("unknown", 0)}（不计 bound，分母不缩）</div>')
        else:
            g3_cell = '<span class="nm">NOT MEASURED</span>'
        if g4.get("states_total") and g4.get("status") in ("FAIL", "PASS"):
            g4_cell = (f'{g4.get("states_measured")}/{g4.get("states_total")} 态 · '
                       f'{g4.get("numerator")}/{g4.get("denominator")} 格 '
                       f'<span class="tag {"bad" if not g4.get("g4_pass") else "ok"}">{e(g4.get("status"))}</span>')
        else:
            g4_cell = '<span class="nm">NOT MEASURED</span>'
        if pix.get("status") == "PROVISIONAL":
            pix_cell = '<span class="tag warn">PROVISIONAL</span>'
        else:
            pix_cell = '<span class="nm">NOT MEASURED</span>'
        if geo.get("max_delta_dp") is None:
            geo_cell = '<span class="nm">NOT MEASURED</span>'
        else:
            tool_dp = geo.get("tool_threshold_dp") or (c.get("rules", {}).get("g4", {}) or {}).get("tool_delta_dp") or 4
            geo_cell = f'{geo["max_delta_dp"]}dp / 工具阈值 {tool_dp}dp（G4 账本口径 ≤2dp）'
        gates_attr = "".join(gk for gk in GATES if g.get(gk))
        rows.append(
            f'<tr id="contract-row-{e(r["id"])}" data-inspect="contract:{e(r["id"])}" data-gates="{e(gates_attr)}">'
            f'<td data-label="面"><span class="mono">{e(r["id"])}</span><br><span class="muted">{e(r["name"])}</span></td>'
            f'<td data-label="任务">{e(", ".join(r.get("task_ids") or []))}</td>'
            f'<td data-label="G1-G5">{dots}</td>'
            f'<td data-label="anchors">{anchors}</td>'
            f'<td data-label="bound">{bound}</td>'
            f'<td data-label="G3 绑定分类">{g3_cell}</td>'
            f'<td data-label="coverage">{cov}</td>'
            f'<td data-label="G4 状态格">{g4_cell}</td>'
            f'<td data-label="geometry">{geo_cell}</td>'
            f'<td data-label="pixel" class="pixel-cell">{pix_cell}</td>'
            f'<td data-label="accepted"><span class="tag {"ok" if r.get("accepted") else "bad"}">{"true" if r.get("accepted") else "false"}</span></td></tr>'
        )
    gate_fb = '<button data-gate-filter="all" class="active">全部 14 面</button>' + "".join(
        f'<button data-gate-filter="{gk}">{gk} 已过</button>' for gk in GATES)
    # 到 G3、G4 未过（stage=G3 的两面）：G4 fail_reasons + tasks 滚动轴裁定原文
    g3_rows = [r for r in c["rows"] if r.get("stage") == "G3"]
    near = []
    for r in g3_rows:
        g4 = r.get("g4") or {}
        reasons = "".join(f"<li>{e(x)}</li>" for x in (g4.get("fail_reasons") or []))
        verdict = ""
        note = r.get("note") or ""
        if "裁定：" in note:
            verdict = note.split("裁定：", 1)[1].strip()
        verdict_html = (f'<div class="sc-formula" style="margin-top:6px"><b>2026-12-08 裁定（原文）：</b>{e(verdict)}</div>'
                        if verdict else "")
        ev0 = (r.get("evidence") or [""])[0]
        near.append(
            f'<div class="subcard" data-inspect="contract:{e(r["id"])}">'
            f'<div class="sc-head"><b>{e(r["id"])}</b><span class="tag warn">到 G3 · G4 未过</span></div>'
            f'<div class="sc-formula">{e(r["name"])}；G3 {e((r.get("g3") or {}).get("status"))}；'
            f'G4 {e(g4.get("status"))}：{_g4_summary(g4)}</div>'
            f'<ul class="clean" style="margin:4px 0">{reasons}</ul>'
            f'{verdict_html}'
            f'<div class="src">证据：{e(ev0)}</div></div>')
    notes = "".join(f"<li>{e(x)}</li>" for x in c.get("caliber_notes", []))
    home_row = next((x for x in g3_rows if x["id"] == "home"), {})
    tasks_row = next((x for x in g3_rows if x["id"] == "tasks"), {})

    def _g4line(rid):
        rr = next((x for x in g3_rows if x["id"] == rid), None)
        if not rr:
            return ""
        g4 = rr.get("g4") or {}
        if g4.get("states_total") is None:
            return ""  # 该面 G4 尚未测量（如 templates），不注入 None/None 文案
        return f'{rid} {g4.get("states_measured")}/{g4.get("states_total")} 态·{g4.get("numerator")}/{g4.get("denominator")} 格'

    verdict_line = (
        f'{_g4line("home")}（G4 覆盖 {pct(home_row.get("coverage"))}）；'
        f'{_g4line("tasks")}（G4 覆盖 {pct(tasks_row.get("coverage"))}）。'
        "tasks normal 对 row y=-4dp 判为滚动轴 CLIPPED（两侧 clippedBottom=true、无 scroll offset 一致证明），"
        "只排除 y/h 轴、节点仍计入覆盖，不放宽到 4dp。"
    )
    bound_routes = "、".join(
        f"{r['id']} {r.get('bound')}/{r.get('anchors')}"
        for r in c["rows"] if (r.get("g3") or {}).get("status") == "BOUND"
    )
    return f"""
    <section class="view" id="view-contract" data-accepted-count="{t['accepted']}">
      <div class="section-head"><h2>③ 契约矩阵 · 14 面 × G1–G5</h2>
        <span class="hint">accepted={t['accepted']}；结构 PASS ≠ 几何 PASS ≠ 到 G4 ≠ accepted</span></div>
      <div class="panel">
        <div class="filterbar">{gate_fb}</div>
        <p class="muted" style="font-size:11.5px;margin:0 0 10px">bound/coverage 为 null 时显示 NOT MEASURED：G3 分类来自 *.bindings.json（exempt/unknown 不计 bound、分母不缩）；G4 分母＝锚点×声明状态（每页 25 态），未跑状态计入分母；pixel 校准前只显示 PROVISIONAL/NOT MEASURED，不写分数。null 不是 0。合计 bound {t.get('bound')}/{t.get('anchors')} 锚点（{bound_routes}）；G3 分类合计：{g3_agg}（共 {t.get('bound')}，exempt/unknown 不计）。</p>
        <div style="overflow-x:auto"><table><thead><tr>
          <th>面</th><th>任务</th><th>G1-G5</th><th>anchors</th><th>bound</th><th>G3 绑定分类</th><th>coverage</th><th>G4 状态格</th><th>geometry</th><th>pixel</th><th>accepted</th>
        </tr></thead><tbody id="contract-body">{"".join(rows)}</tbody></table></div>
      </div>
      <div class="panel"><h3>到 G3、G4 未过（{len(g3_rows)}）</h3>
        <div class="subgrid">{"".join(near)}</div>
        <p class="muted" style="font-size:12px;margin:10px 0 0"><b>口径判词：</b>结构 PASS ≠ 几何 PASS ≠ 到 G4 ≠ accepted。{verdict_line}</p>
      </div>
      <div class="panel"><h3>口径备注 · caliber_notes</h3><ul class="clean">{notes}</ul></div>
    </section>"""


def view_governance(d):
    g = d["governance"]
    cards = []
    for sub in g["subitems"]:
        hist = "历史判断" if sub.get("historical") else "本轮 E0+E1"
        cards.append(
            f'<div class="subcard" data-inspect="gov:{e(sub["key"])}">'
            f'<div class="sc-head"><span>{e(sub["name"])}</span><span class="sc-score">{e(sub["score"])}</span></div>'
            f'<div class="sc-meta"><span class="tag">权重 {e(sub["weight"])}</span><span class="tag ghost">{e(hist)}</span><span>{e(sub.get("tier"))}</span></div>'
            f'<div class="sc-formula">{e(sub.get("formula"))}</div>'
            f'<div class="src">来源：{e(sub.get("source"))}</div>'
            f'<div class="src">as_of：{e(sub.get("as_of"))}</div></div>')
    flags = g.get("flags", {})
    flag_defs = g.get("flag_definitions", {})
    flag_missing = g.get("flag_missing", {})
    flag_labels = {
        "formal_release_ready": "正式发布就绪",
        "controlled_handoff_ready": "受控交接就绪",
        "installer_signed": "安装器签名",
    }
    flag_html = []
    for key in ("formal_release_ready", "controlled_handoff_ready", "installer_signed"):
        val = flags.get(key)
        missing = flag_missing.get(key, [])
        miss_html = "".join(f"<li>{e(m)}</li>" for m in missing)
        extra = ""
        if key == "formal_release_ready" and flags.get("apk_sha256"):
            extra = (f'<div class="src" style="margin-top:6px">现有 APK（debug 签名，非 release 证书）：'
                     f'<span class="mono">{e(flags["apk_sha256"])}</span></div>')
        flag_html.append(
            f'<div class="flagcard {"yes" if val else "no"}" data-inspect="flag:{key}">'
            f'<div class="muted" style="font-size:12px">{e(flag_labels.get(key, key))} · <span class="mono">{e(key)}</span></div>'
            f'<div class="f-val">{"true" if val else "false"}</div>'
            f'<div style="font-size:12px;color:var(--muted);line-height:1.55">{e(flag_defs.get(key, ""))}</div>'
            f'<ul class="clean flagmissing">{miss_html}</ul>{extra}</div>')
    prev_notes = g.get("flag_prev_notes", {})
    prev_html = "".join(
        f'<li><b>{e(k)}（旧口径，已废弃）：</b>{e(v)}</li>'
        for k, v in prev_notes.items()
    )
    ext = []
    for i, ex in enumerate(g.get("external_evidence", [])):
        badge = '<span class="tag bad">have=false 缺</span>' if not ex.get("have") else '<span class="tag ok">have=true 有</span>'
        ext.append(
            f'<li data-inspect="ext:{i}"><div class="rowline"><span class="rtext">{e(ex["item"])}</span>{badge}</div>'
            f'<div class="src" style="margin-top:4px">{e(ex.get("note"))}</div></li>')
    drift_rows = []
    for i, dr in enumerate(g.get("drift", [])):
        drift_rows.append(
            f'<tr data-inspect="drift:{i}"><td data-label="事项">{e(dr["item"])}</td>'
            f'<td data-label="from">{e(dr["from"])}</td><td data-label="to">{e(dr["to"])}</td>'
            f'<td data-label="status"><span class="tag warn">{e(dr["status"])}</span></td>'
            f'<td data-label="source" class="src">{e(dr.get("source"))}</td></tr>')
    std = g.get("standard", {})
    cs = g.get("cold_start", {})
    return f"""
    <section class="view" id="view-governance">
      <div class="section-head"><h2>④ 治理账面</h2><span class="hint">复合 {g['composite']['score']} = 四子项等权 0.25；审计打分，非项目自报</span></div>
      <div class="panel"><h3>复合分 {g['composite']['score']}</h3>
        <p style="font-size:12.5px;margin:0 0 6px">{e(g['composite'].get('formula'))}</p>
        <p class="muted" style="font-size:12px;margin:0">{e(g['composite'].get('note'))}</p></div>
      <div class="panel"><h3>四子项（各 0.25 权重）</h3><div class="subgrid">{"".join(cards)}</div></div>
      <div class="panel"><h3>三个交付标志（2026-12-08 新口径，全部 false）</h3><div class="flagrow">{"".join(flag_html)}</div></div>
      <div class="panel"><h3>标志规则来源与旧口径留档</h3>
        <p class="src" style="margin:0 0 8px">规则来源：{e(g.get('flag_rule_source'))}；定义见 governance.flag_definitions，缺什么见 governance.flag_missing。</p>
        <details><summary class="muted" style="font-size:12.5px;cursor:pointer">flag_prev_notes · 旧口径说明（已废弃，不作为当前值；controlled_handoff 旧 true 已改 false）</summary>
          <ul class="clean" style="margin-top:8px">{prev_html}</ul>
        </details>
      </div>
      <div class="panel"><h3>外部证据清单（{sum(1 for x in g.get('external_evidence',[]) if not x.get('have'))} 项 have=false 红标）</h3>
        <ul class="clean">{"".join(ext)}</ul></div>
      <div class="panel" data-inspect="cold" style="cursor:pointer"><h3>冷启动 R1–R4</h3>
        <p style="font-size:13px;margin:0 0 6px">通过 <b>{cs.get('passed')}/{cs.get('total_phases')}</b>；第一个外部 BLOCKED = <b>I1</b>（arm64 真机 offline + 币安测试账号缺失）。</p>
        <p class="muted" style="font-size:12px;margin:0 0 6px">{e(cs.get('first_blocked'))}</p>
        <p class="src">{e(cs.get('source'))}</p>
        <p class="muted" style="font-size:12px;margin:6px 0 0">{e(cs.get('note'))}</p></div>
      <div class="panel"><h3>漂移表（含 CI 反向漂移：#35 failed，链接原样保留为文本）</h3>
        <div style="overflow-x:auto"><table><thead><tr><th>事项</th><th>from</th><th>to</th><th>status</th><th>source</th></tr></thead>
        <tbody>{"".join(drift_rows)}</tbody></table></div></div>
      <div class="panel"><h3>GAP 标准判定（历史快照，未复评）</h3>
        <p style="font-size:13px;margin:0">PASS <b>{std.get('pass')}</b> / PARTIAL <b>{std.get('partial')}</b> / FAIL <b>{std.get('fail')}</b> / BLOCKED <b>{std.get('blocked')}</b>
        <span class="tag warn">as_of {e(std.get('as_of'))} · 历史判断，不得写成当前值</span></p>
        <p class="src" style="margin-top:6px">{e(std.get('source'))}</p></div>
    </section>"""


def view_chain(d):
    ch = d["chain"]
    segs = []
    for i, seg in enumerate(ch["segments"], 1):
        ev = seg.get("evidence") or []
        ev_html = "".join(f"<div class='cs-ev'>· {e(x)}</div>" for x in ev[:2])
        if len(ev) > 2:
            ev_html += f"<div class='cs-ev muted'>…另有 {len(ev) - 2} 条证据，点击看 inspector</div>"
        segs.append(
            f'<div class="chainseg" data-inspect="chain:{e(seg["id"])}">'
            f'<div class="cs-idx">{i:02d}</div>'
            f'<div><div class="cs-name">{e(seg["name"])} <span class="tag ghost">{e(seg.get("verdict"))}</span></div>'
            f'<div class="cs-flow"><b>输入：</b>{e(seg.get("input"))}<br><b>输出：</b>{e(seg.get("output"))}</div>'
            f'{ev_html}'
            f'<div class="src" style="margin-top:5px">来源：{e(seg.get("source"))} · as_of {e(seg.get("as_of"))} · {e(seg.get("tier"))}</div></div>'
            f'<div class="cs-score"><div class="v">{e(seg["score"])}</div><div class="w">权重 {e(seg["weight"])}</div></div></div>')
    total = ch["total"]
    return f"""
    <section class="view" id="view-chain">
      <div class="section-head"><h2>⑤ 全链路价值流 · 7 段</h2><span class="hint">权重和 1.00 · 总分 {total['score']} · 审计打分</span></div>
      <div class="panel"><h3>总分 {total['score']}（{e(total.get('formula'))}）</h3>
        <p class="muted" style="font-size:12px;margin:0">{e(total.get('cross_check'))}</p></div>
      {"".join(segs)}
      <div class="verdictbar"><div class="vb-title">链路 {total['score']} 不等于可交付</div>
        <div class="vb-body">{e(ch.get('deliverable'))}</div></div>
    </section>"""


def view_pulse(d):
    p = d["pulse"]
    sm = p["summary"]
    # 方向分布
    dirs = sm.get("directions", {})
    dmax = max(dirs.values()) if dirs else 1
    dir_rows = "".join(
        f'<div class="barrow"><span>{e(k)}</span><div class="bar"><i style="width:{v / dmax * 100:.1f}%"></i></div><span class="bn">{v}</span></div>'
        for k, v in sorted(dirs.items(), key=lambda kv: -kv[1]))
    # 模块 Top
    mods = sorted(sm.get("modules", {}).items(), key=lambda kv: -kv[1])[:8]
    mod_chips = "".join(f'<span class="modchip">{e(k)} <b>{v}</b></span>' for k, v in mods)
    # 日提交
    daily = sm.get("daily", {})
    dmax2 = max(daily.values()) if daily else 1
    daily_rows = "".join(
        f'<div class="barrow"><span>{e(k[5:])}</span><div class="bar"><i class="ok" style="width:{v / dmax2 * 100:.1f}%"></i></div><span class="bn">{v}</span></div>'
        for k, v in sorted(daily.items()))
    # 分支
    br = (p.get("branches") or [{}])[0]
    origin = p.get("origin", {})
    branch_html = f"""
    <table><thead><tr><th>分支</th><th>SHA</th><th>日期</th><th>ahead</th><th>behind</th><th>upstream</th><th>upstream ahead/behind</th></tr></thead><tbody>
      <tr><td data-label="分支"><b>{e(br.get('name'))}</b>{" <span class='tag ok'>current</span>" if br.get('current') else ""}</td>
      <td data-label="SHA" class="mono">{e(br.get('sha'))}</td><td data-label="日期">{e(br.get('date'))}</td>
      <td data-label="ahead">{e(br.get('ahead'))}</td><td data-label="behind">{e(br.get('behind'))}</td>
      <td data-label="upstream">{e(br.get('upstream'))}</td><td data-label="upstream ahead/behind">{e(br.get('upstream_ahead'))}/{e(br.get('upstream_behind'))}</td></tr>
    </tbody></table>
    <p class="src" style="margin-top:6px">origin：{e(origin.get('url'))}；{e(origin.get('note'))}</p>"""
    # 未提交模块归类
    um = sm.get("uncommitted_modules", {})
    um_chips = "".join(f'<span class="modchip">{e(k)} <b>{v}</b></span>' for k, v in sorted(um.items(), key=lambda kv: -kv[1]))
    uc_rows = []
    for u in p.get("uncommitted", []):
        uc_rows.append(
            f'<tr data-inspect="uc:{e(u["path"])}"><td data-label="状态"><span class="tag {"warn" if u.get("status")=="M" else "ghost"}">{e(u.get("status"))}</span></td>'
            f'<td data-label="路径" class="mono">{e(u["path"])}</td><td data-label="模块">{e(u.get("module"))}</td>'
            f'<td data-label="staged">{"是" if u.get("staged") else "否"}</td></tr>')
    latest24 = p.get("commits", [])[:24]
    c_rows = "".join(
        f'<tr data-inspect="commit:{e(cm["sha"])}"><td data-label="SHA" class="mono">{e(cm["sha"][:7])}</td>'
        f'<td data-label="日期">{e(cm["date"])}</td><td data-label="方向"><span class="tag">{e(cm.get("direction"))}</span></td>'
        f'<td data-label="提交">{e(cm["subject"])}</td></tr>' for cm in latest24)
    return f"""
    <section class="view" id="view-pulse">
      <div class="section-head"><h2>⑥ 变更脉搏 · 近 7 天</h2>
        <span class="hint">窗口 {p['window']['days']} 天 · 生成于 {e(p.get('generated_at'))} · 页面只列最新 24 条，全量 {sm['commits']} 条在 data/pulse.json</span></div>
      <div class="panel"><h3>总览</h3>
        <div class="grid kpi-grid">
          <div class="kpi"><div class="k-label">提交</div><div class="k-value">{sm['commits']}</div><div class="k-sub">近 7 天（pulse.summary.commits）</div></div>
          <div class="kpi"><div class="k-label">未提交</div><div class="k-value">{sm['uncommitted']}</div><div class="k-sub">{sm['uncommitted_status'].get('M',0)} M + {sm['uncommitted_status'].get('??',0)} ??；staged {sm.get('uncommitted_staged')} / not-staged {sm.get('uncommitted_not_staged')}</div></div>
          <div class="kpi"><div class="k-label">当前分支</div><div class="k-value" style="font-size:20px">{e(p.get('branch_current'))}</div><div class="k-sub">ahead {sm['current_branch_vs_main']['ahead']} / behind {sm['current_branch_vs_main']['behind']}</div></div>
        </div></div>
      <div class="panel"><h3>方向分布</h3><div class="bars">{dir_rows}</div></div>
      <div class="panel"><h3>模块 Top（按提交文件命中次数）</h3><div class="modchips">{mod_chips}</div></div>
      <div class="panel"><h3>日提交量</h3><div class="bars">{daily_rows}</div>
        <p class="muted" style="font-size:12px;margin:8px 0 0">12-05 ~ 12-07 为 0：工作未提交（52 项未提交），不是没有改动；提交只统计已入库 commit。</p></div>
      <div class="panel"><h3>分支表</h3>{branch_html}</div>
      <div class="panel"><h3>未提交 52 项 · 按模块归类（31 M + 21 ??）</h3>
        <div class="modchips">{um_chips}</div>
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:10px;margin-top:12px">
          <div class="flagcard yes"><b>入库（M 已跟踪修改，31 项）</b><div style="font-size:12px;color:var(--muted);margin-top:4px">核对 diff 后按主题提交；生成器不执行 git add/commit。</div></div>
          <div class="flagcard"><b>归档（?? 未跟踪，21 项）</b><div style="font-size:12px;color:var(--muted);margin-top:4px">证据 EVIDENCE/、任务卡 TASKS/、数据副本 data/ 等应入库；临时产物不入库。</div></div>
          <div class="flagcard no"><b>丢弃（临时/可再生产物）</b><div style="font-size:12px;color:var(--muted);margin-top:4px">确认可由脚本重建的缓存/构建产物可丢弃；删除前由人确认，生成器不删文件。</div></div>
        </div>
        <details><summary>展开全部 52 项未提交清单（点击行看 inspector）</summary>
          <div style="overflow-x:auto;margin-top:8px"><table><thead><tr><th>状态</th><th>路径</th><th>模块</th><th>staged</th></tr></thead>
          <tbody>{uc_rows}</tbody></table></div></details>
      </div>
      <div class="panel"><h3>最新 24 条提交（全量 {sm['commits']} 条在 data/pulse.json）</h3>
        <div style="overflow-x:auto"><table><thead><tr><th>SHA</th><th>日期</th><th>方向</th><th>提交</th></tr></thead>
        <tbody>{c_rows}</tbody></table></div></div>
    </section>"""


# ---------------------------------------------------------------- 组装
def build_html(d, state_blockers, amap, gen_time):
    nav = ['<nav class="sidenav"><div class="brand">AutoTask 控制室<small>静态基线快照 · 六视图</small></div>']
    for i, (r, label) in enumerate(ROUTES, 1):
        nav.append(f'<a href="#{r}" data-route="{r}" class="{"active" if r == "board" else ""}"><span class="n">{i:02d}</span>{label}</a>')
    nav.append('<div class="navfoot">数据源：data/*.json（5 份只读副本）<br>STATE.json 只读 blockers<br>生成器：generate_baseline.py<br>重跑即重写，不手改 HTML 数字</div></nav>')
    nav_html = "".join(nav)

    # head 语义：顶层 head=业务数据测量时 commit（允许落后 HEAD）；_refresh.source_head=本次刷新运行时 HEAD。
    refresh_meta = d["surfaces"].get("_refresh") or {}
    measure_head = d["surfaces"].get("head") or "—"
    source_head = refresh_meta.get("source_head") or measure_head
    refresh_at = refresh_meta.get("generated_at") or gen_time
    dirty_flag = refresh_meta.get("dirty")
    dirty_label = "脏树（有未提交改动）" if dirty_flag == "true" else ("干净" if dirty_flag == "false" else "未知")

    topbar = f"""
    <header class="topbar">
      <div class="tb-title">AutoTask 项目控制室</div>
      <div class="tb-meta">
        <span>HTML 生成时间 <b>{e(gen_time)}</b></span>
        <span>数据测量提交 <b data-source-head="{e(source_head)}" title="顶层 head=该数据被测量时的 commit，允许落后当前 HEAD；新鲜度按 _inputs digest 判定">{e(measure_head)}</b></span>
        <span>刷新运行 <b data-generated-at="{e(refresh_at)}">{e(refresh_at)}</b></span>
        <span>工作树 <b data-dirty="{e(dirty_flag or "unknown")}">{e(dirty_label)}</b></span>
        <span>数据源 <b>data/surfaces.json · contract.json · governance.json · chain.json · pulse.json</b> + ../../STATE.json（只读）</span>
        <span>规则/证据引用（只引用不复制）<b>docs/governance/MEASUREMENT-RULES.md · design/final/contract/RULER.md · thresholds.json · *.bindings.json · EVIDENCE/2026-12-08/g4-eval/g4-state.json</b></span>
        <span>快照性质 <b>静态文件 · 非实时</b>；重跑 generate_baseline.py 刷新</span>
      </div>
      <div class="fontswitch" role="group" aria-label="字体切换">
        <button data-font="song-head" class="active">宋标题·黑正文</button>
        <button data-font="sans">全黑</button>
        <button data-font="song">全宋</button>
        <button data-font="mono">全等宽</button>
      </div>
    </header>"""

    views = "".join([
        view_board(d, state_blockers),
        view_prototypes(d, amap),
        view_contract(d),
        view_governance(d),
        view_chain(d),
        view_pulse(d),
    ])

    inspect = build_inspect(d["surfaces"], d["contract"], d["governance"], d["chain"], d["pulse"], state_blockers, amap)
    inspect_json = json.dumps(inspect, ensure_ascii=False).replace("</", "<\\/")

    return f"""<!doctype html>
<html lang="zh-CN" data-font="song-head">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>AutoTask 项目控制室 · 基线快照 {e(d['surfaces'].get('as_of'))}</title>
<style>{CSS}</style>
</head>
<body>
{nav_html}
<div class="rightcol">
{topbar}
<main>
{views}
</main>
</div>
<div id="inspector-backdrop"></div>
<aside id="inspector" aria-label="证据检查器"></aside>
<script id="inspect-data" type="application/json">{inspect_json}</script>
<script>{JS}</script>
</body>
</html>"""


# ---------------------------------------------------------------- 自检
def run_checks(html_text, d, amap):
    fails, passes = [], []

    def check(name, ok, detail=""):
        (passes if ok else fails).append((name, detail))

    # 1. 六个 section id
    for r, _ in ROUTES:
        check(f"section#view-{r} 存在", f'id="view-{r}"' in html_text)
    # 2. 六个 hash 路由项
    for r, _ in ROUTES:
        check(f"hash 路由 #{r}", f'data-route="{r}"' in html_text and f'href="#{r}"' in html_text)
    # 3. 63 个 tile
    n_tiles = html_text.count('data-tile="surface"')
    check("原型墙 tile 数 = 63", n_tiles == len(d["surfaces"]["surfaces"]) == 63, f"实际 {n_tiles}")
    # 4. 无外部资源加载（src/href/url/@import 指向 http）；正文证据 URL 作为文本保留
    ext_res = re.findall(r'(?:src|href)\s*=\s*["\']https?://|url\(\s*["\']?https?://|@import[^;]*https?://', html_text)
    check("无 http(s) 外部资源引用", not ext_res, f"命中 {len(ext_res)} 处")
    # 5. assets 图片路径全部存在
    img_srcs = re.findall(r'<img[^>]+src="(assets/[^"]+)"', html_text)
    missing = [s for s in img_srcs if not (BOARD_DIR / s).is_file()]
    check("assets 图片路径全部在磁盘存在", len(img_srcs) == 14 and not missing,
          f"引用 {len(img_srcs)} 张，缺失 {missing}")
    # 6. 六个 KPI 与 data 一致
    t = d["contract"]["totals"]; den = d["surfaces"]["denominator"]
    expected = {
        "surface-cover": f"{den['by_state']['measured']}/{den['total']}",
        "contract-cover": f"{t['surfaces']}/{den['total']}",
        "state-cell-cover": t["coverage_state_cells"],
        "gov": str(d["governance"]["composite"]["score"]),
        "chain": str(d["chain"]["total"]["score"]),
        "ruler": "NOT MEASURED",
    }
    for key, val in expected.items():
        m = re.search(r'data-kpi="' + re.escape(key) + r'"[^>]*data-expect="([^"]*)"', html_text)
        check(f"KPI {key} = {val}", bool(m) and m.group(1) == val, f"HTML={m.group(1) if m else '缺失'}")
    # 7. accepted=true 数量与 contract.json 一致
    acc_true = sum(1 for r in d["contract"]["rows"] if r.get("accepted"))
    check("accepted=true 数量 = contract.totals.accepted（仍为 0）",
          acc_true == t["accepted"] == 0 and f'data-accepted-count="{t["accepted"]}"' in html_text,
          f"rows={acc_true}, totals={t['accepted']}")
    # 8. P0 尺子：旧废弃百分比字面量不得出现在整份 HTML（含内嵌 inspector JSON 岛）。
    #    needle 用拼接构造，避免生成器源码自身命中该字面量。
    forbidden = "12" + "%"
    check("页面不含旧废弃百分比字面量（拼接检测，含 JSON 岛）", forbidden not in html_text)
    # 9. G3 计数与 contract.rows 中 gates.G3=true 一致，看板阶段带同步（不硬编码 2；templates 合并后为 3）
    g3_n = sum(1 for r in d["contract"]["rows"] if (r.get("gates") or {}).get("G3"))
    check("contract.totals.G3 与 rows.gates.G3 一致", t.get("G3") == g3_n, f"totals={t.get('G3')} rows={g3_n}")
    g3_chip = re.search(r'<div class="s-g">G3</div>\s*<div class="s-n">(\d+)', html_text)
    check("看板 G3 阶段带与 totals.G3 一致", bool(g3_chip) and g3_chip.group(1) == str(g3_n),
          g3_chip.group(1) if g3_chip else "缺失")
    # 10. 状态格覆盖与 totals 一致（数据驱动，不硬编码具体分子）
    cells = str(t.get("coverage_state_cells") or "")
    check(f"状态格覆盖文本含 {cells}",
          bool(re.fullmatch(r"\d+/\d+", cells)) and cells in html_text)
    # 11. 三个标志键都在、值与数据一致、面板可点；且 accepted=0 时不允许 formal_release_ready=true
    for fk in ("formal_release_ready", "controlled_handoff_ready", "installer_signed"):
        flag_val = d["governance"].get("flags", {}).get(fk)
        check(f"标志 {fk} 存在且值为 {str(flag_val).lower()}",
              isinstance(flag_val, bool) and f'data-inspect="flag:{fk}"' in html_text,
              f"flags={flag_val}")
    check("accepted=0 时 formal_release_ready 不得为 true",
          not (t.get("accepted") == 0 and d["governance"].get("flags", {}).get("formal_release_ready") is True))
    # 12. contract pixel 列只显示 PROVISIONAL/NOT MEASURED，不出现数值分数
    pix_cells = re.findall(r'<td data-label="pixel" class="pixel-cell"[^>]*>(.*?)</td>', html_text, re.S)
    pix_bad = []
    for c in pix_cells:
        txt = re.sub(r"<[^>]+>", "", c)
        if re.search(r"\d", txt):
            pix_bad.append(txt.strip())
    check("contract pixel 列 14 格且无数值分数", len(pix_cells) == 14 and not pix_bad,
          f"单元格 {len(pix_cells)} 个，异常 {pix_bad}")
    # 13. RULER 总分固定 NOT MEASURED
    ruler_m = re.search(r'data-kpi="ruler"[^>]*data-expect="([^"]*)"', html_text)
    check("RULER 总分显示 NOT MEASURED", bool(ruler_m) and ruler_m.group(1) == "NOT MEASURED",
          ruler_m.group(1) if ruler_m else "缺失")
    # 附加：63 面 inspector 键齐全
    n_insp = sum(1 for s in d["surfaces"]["surfaces"] if f'data-inspect="surface:{s["id"]}"' in html_text)
    check("63 面均有可点击 inspector 入口", n_insp == 63, f"实际 {n_insp}")
    # 移动端 390/360 防横向溢出回归：860 断点必须真降 min-content，不能只靠 overflow:hidden
    m860 = re.search(r"@media\s*\(max-width:\s*860px\)\s*\{(.*?)\n\}", html_text, re.S)
    block860 = re.sub(r"\s+", " ", m860.group(1)) if m860 else ""
    check("移动端 860px 断点存在", bool(m860))
    check("移动端 .rightcol margin-left:0", bool(re.search(r"\.rightcol\{[^}]*margin-left:0", block860)))
    check("移动端 .topbar flex-wrap:wrap", bool(re.search(r"\.topbar\{[^}]*flex-wrap:wrap", block860)))
    check("移动端 .topbar .tb-meta 可换行且 min-width:0",
          bool(re.search(r"\.topbar \.tb-meta\{[^}]*flex-wrap:wrap", block860)) and
          bool(re.search(r"\.topbar \.tb-meta\{[^}]*min-width:0", block860)))
    check("移动端 .fontswitch 按钮组可换行", bool(re.search(r"\.fontswitch\{[^}]*flex-wrap:wrap", block860)))
    check("移动端 .sidenav 内部横滚且 min-width:0",
          bool(re.search(r"\.sidenav\{[^}]*overflow-x:auto", block860)) and "min-width:0" in block860)
    check("移动端网格 minmax(0,1fr) 防撑宽", "minmax(0,1fr)" in block860)
    check("移动端 html/body overflow-x:clip 兜底", "overflow-x:clip" in block860)
    check("移动端 blocker 网格降级单列", bool(re.search(r"\.blocker-grid\{[^}]*grid-template-columns:1fr", block860)))
    return passes, fails


def main():
    ap = argparse.ArgumentParser(description="生成 AUTOTASK-BASELINE.html")
    ap.add_argument("--check", action="store_true", help="生成后跑自检，失败退出码 1")
    args = ap.parse_args()

    d = {
        "surfaces": load_json("surfaces.json"),
        "contract": load_json("contract.json"),
        "governance": load_json("governance.json"),
        "chain": load_json("chain.json"),
        "pulse": load_json("pulse.json"),
    }
    # 呈现层脱敏：仅作用于内存副本与输出 HTML，不修改 data/*.json 磁盘文件
    d = sanitize_obj(d)
    state_blockers = [sanitize_text(x) for x in read_state_blockers()]
    copied = sync_assets()
    amap = asset_map()
    gen_time = _dt.datetime.now().astimezone().isoformat(timespec="seconds")
    html_text = build_html(d, state_blockers, amap, gen_time)
    # --check 只校验、不落盘：避免每次跑门禁都把带时间戳的 HTML 变成脏文件
    if not args.check:
        OUT_HTML.write_text(html_text, encoding="utf-8")
        print(f"[ok] 写入 {OUT_HTML} ({len(html_text.encode('utf-8'))} bytes)")
    else:
        print(f"[check] 只在内存构建，不写 {OUT_HTML.name} ({len(html_text.encode('utf-8'))} bytes)")
    if copied:
        print(f"[ok] 复制预览图 {len(copied)} 张 -> {ASSET_DIR}")
    print(f"[ok] assets 映射 {len(amap)} 张；STATE blockers {len(state_blockers)} 条（只读）")

    if args.check:
        passes, fails = run_checks(html_text, d, amap)
        for name, detail in passes:
            print(f"  PASS  {name}" + (f"  ({detail})" if detail else ""))
        for name, detail in fails:
            print(f"  FAIL  {name}" + (f"  ({detail})" if detail else ""))
        print(f"\n自检：{len(passes)} PASS / {len(fails)} FAIL")
        sys.exit(0 if not fails else 1)


if __name__ == "__main__":
    main()
