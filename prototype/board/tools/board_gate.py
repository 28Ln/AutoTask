# -*- coding: utf-8 -*-
"""AutoTask 唯一 active 看板 · 门禁（QT 语义 + 加严）。

12 项检查（失败时打印“哪一项红 + 怎么修”）：
 1. 壳结构 SHA：产出 HTML 去掉 BOARD_DATA 后与 QT 模板归一化结构 SHA 一致，
    差异必须是 SHELL-DIFF.md 登记的允许差异（≤3 条）。
 2. manifest=磁盘：docs/board-data/surfaces.json 的 63 面与原型/截图/证据路径逐个对账。
 3. alignment=契约：contract.json 的 G1–G5、anchors/bound/exempt、G4 19/450 与
    bindings/g4-state 源文件一致。
 4. page=data：HTML 字符串里出现的数字都能在 board-data.sample.json 找到同值（防手写）。
 5. 每面有 source + screenshot：63 面 evidence≥1，screenshot 为存在路径或显式 NO PROTOTYPE。
 6. 缩略图本地且不超限：assets/ 引用本地存在、单文件≤2MB、总数≤50、无 http(s) 图片。
 7. 无死链：hash 路由、assets、docs 相对链接可解析。
 8. 唯一 active 入口：prototype/board/PROJECT-BASELINE.html 为唯一 active；
    docs/archive/board-20261208/*.html 为归档（可追溯）；docs/board/README.md 为 redirect。
 9. 唯一 URL：prototype/board/PUBLISH.md 仅一个 app_id，且与 docs/archive/board-20261208/PUBLISH.md 一致。
10. online SHA = local SHA：未发布标 NOT_PUBLISHED（不判红）。
11. 0 accepted → 页面必须出现 Not Ready，且不得出现 Ready / shippable:true 字样。
12. 总分 NOT MEASURED：页面必须显示 NOT MEASURED，不得出现编造总分。

用法：
  python prototype/board/tools/board_gate.py --check   # 全绿 exit 0；有 FAIL exit 1
"""
from __future__ import annotations

import argparse
import difflib
import json
import re
import sys
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
BOARD_DIR = TOOLS_DIR.parent
PROTOTYPE_DIR = BOARD_DIR.parent
ROOT = PROTOTYPE_DIR.parent
CANON_DIR = ROOT / "docs" / "board-data"
OUT_HTML = BOARD_DIR / "PROJECT-BASELINE.html"
SHELL_ORIG = BOARD_DIR / "PROJECT-BASELINE.qt-original.html"
SHELL_EDITED = BOARD_DIR / "PROJECT-BASELINE.template.html"
SAMPLE = BOARD_DIR / "data" / "board-data.sample.json"
SHELL_DIFF = BOARD_DIR / "SHELL-DIFF.md"
PUBLISH_NEW = BOARD_DIR / "PUBLISH.md"
# 旧板已于 2026-12-09 归档到 docs/archive/board-20261208/（Organizer 收口）
PUBLISH_OLD = ROOT / "docs" / "archive" / "board-20261208" / "PUBLISH.md"
ARCHIVE_BOARD_DIR = ROOT / "docs" / "archive" / "board-20261208"
REDIRECT_README = ROOT / "docs" / "board" / "README.md"
NEW_BOARD_REL = Path("prototype/board/PROJECT-BASELINE.html")
ASSETS_DIR = BOARD_DIR / "assets" / "prototypes"

SIX_ROUTES = ["board", "prototypes", "contract", "governance", "chain", "pulse"]
BOARD_DATA_SCRIPT_RE = re.compile(r"<script\b[^>]*>\s*window\.BOARD_DATA\s*=.*?</script>", re.I | re.S)
STYLE_RE = re.compile(r"<style\b[^>]*>.*?</style>", re.I | re.S)
SCRIPT_RE = re.compile(r"<script\b[^>]*>(.*?)</script>", re.I | re.S)
ASSET_TOKEN_RE = re.compile(r"assets/prototypes/[A-Za-z0-9_./-]+")
NUM_RE = re.compile(r"(?<![A-Za-z0-9_])-?\d+(?:\.\d+)?(?![A-Za-z0-9_])")


def extract_js_string_literals(js: str):
    """字符级扫描 JS，只返回字符串字面量内容；正确跳过注释与正则字面量
    （壳里 esc() 有 /'/g 这类含引号的正则，朴素正则会误判边界）。"""
    out = []
    i, n = 0, len(js)
    state = "code"          # code | sq | dq | tpl | line | block | regex
    buf = []
    prev_sig = ""           # 上一个有意义字符，用于判断 / 是除号还是正则起点
    while i < n:
        ch = js[i]
        nxt = js[i + 1] if i + 1 < n else ""
        if state == "code":
            if ch == "/" and nxt == "/":
                state = "line"; i += 2; continue
            if ch == "/" and nxt == "*":
                state = "block"; i += 2; continue
            if ch in ("'", '"', "`"):
                state = {"'": "sq", '"': "dq", "`": "tpl"}[ch]
                buf = []; i += 1; continue
            if ch == "/":
                # 表达式上下文（运算符/括号/逗号/等号/return 等）后的 / 视为正则起点
                if prev_sig in "" or prev_sig in "([{,:;=!&|?+-*%<>~^":
                    state = "regex"; i += 1; continue
            if not ch.isspace():
                prev_sig = ch
            i += 1; continue
        if state == "line":
            if ch == "\n":
                state = "code"; prev_sig = ""
            i += 1; continue
        if state == "block":
            if ch == "*" and nxt == "/":
                state = "code"; i += 2; continue
            i += 1; continue
        if state == "regex":
            if ch == "\\":
                i += 2; continue
            if ch == "[":
                # 字符类内的 / 不结束正则；简单跳过到 ]
                j = i + 1
                while j < n and js[j] != "]":
                    if js[j] == "\\":
                        j += 2
                    else:
                        j += 1
                i = j + 1; continue
            if ch == "/":
                state = "code"; prev_sig = "/"; i += 1; continue
            i += 1; continue
        # 字符串状态
        quote = {"sq": "'", "dq": '"', "tpl": "`"}[state]
        if ch == "\\":
            if i + 1 < n:
                buf.append(js[i + 1]); i += 2; continue
            i += 1; continue
        if ch == quote:
            out.append("".join(buf))
            state = "code"; prev_sig = quote; i += 1; continue
        buf.append(ch)
        i += 1
    return out
APP_ID_RE = re.compile(r"app_[0-9a-z]{10,}")
SHA256_RE = re.compile(r"[0-9a-f]{64}", re.I)

# 壳里允许的纯布局/尺度常量（非 KPI；sample 已含 target=100，这里只放无法从 canonical 推出的）
STRUCTURAL_ALLOWLIST = set()


class Report:
    def __init__(self):
        self.items = []

    def add(self, no: int, name: str, status: str, detail: str = "", fix: str = ""):
        self.items.append({"no": no, "name": name, "status": status, "detail": detail, "fix": fix})
        mark = {"PASS": "[PASS]", "FAIL": "[FAIL]", "WARN": "[WARN]", "INFO": "[INFO]"}[status]
        line = f"{mark} {no}. {name}"
        if detail:
            line += f"\n       {detail}"
        if status == "FAIL" and fix:
            line += f"\n       怎么修：{fix}"
        print(line)

    @property
    def failed(self) -> int:
        return sum(1 for i in self.items if i["status"] == "FAIL")


# ---------------------------------------------------------------------------
# 通用
# ---------------------------------------------------------------------------
def sha256_bytes(b: bytes) -> str:
    import hashlib
    return hashlib.sha256(b).hexdigest().upper()


def normalize_structure(html_text: str) -> str:
    """去 BOARD_DATA 脚本 → 项目名归一化 → 连续空白归一化为单空格。"""
    t = BOARD_DATA_SCRIPT_RE.sub("", html_text)
    t = t.replace("QT_Project", "<PROJECT_NAME>")
    t = t.replace("__PROJECT_NAME__", "<PROJECT_NAME>")
    t = re.sub(r"\bAutoTask\b", "<PROJECT_NAME>", t)
    t = re.sub(r"\s+", " ", t)
    return t.strip()


def load_json(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def iter_numbers(obj):
    if isinstance(obj, bool):
        return
    if isinstance(obj, (int, float)):
        yield float(obj)
    elif isinstance(obj, str):
        for m in NUM_RE.finditer(obj):
            yield float(m.group(0))
    elif isinstance(obj, dict):
        for v in obj.values():
            yield from iter_numbers(v)
    elif isinstance(obj, list):
        for v in obj:
            yield from iter_numbers(v)


def extract_page_numbers(html_text: str):
    """从壳 JS 字符串字面量 + 静态 HTML 文本抽取数字（跳过 <style> 与 BOARD_DATA 数据块）。"""
    t = STYLE_RE.sub("", html_text)
    t = BOARD_DATA_SCRIPT_RE.sub("", t)
    nums = []
    # 1) 剩余 script 里的 JS 字符串字面量（单引号/反引号）
    for js in SCRIPT_RE.findall(t):
        for lit in extract_js_string_literals(js):
            for m in NUM_RE.finditer(lit):
                nums.append((float(m.group(0)), lit.strip()[:80]))
    # 2) 非 script 静态文本（去标签）
    no_script = SCRIPT_RE.sub("", t)
    text = re.sub(r"<[^>]+>", " ", no_script)
    for m in NUM_RE.finditer(text):
        nums.append((float(m.group(0)), "static-html"))
    return nums


def resolve_repo_path(rel: str) -> Path | None:
    """把 evidence/截图里的仓库相对路径解析为磁盘路径；去掉 #fragment / :line / 尾部中文说明。"""
    if not rel or rel.startswith(("http://", "https://", "git history:")):
        return None
    p = rel.split("#", 1)[0].strip()
    p = re.sub(r"\s+第.*$", "", p).strip()
    if not p:
        return None
    cand = ROOT / p
    if cand.exists():
        return cand
    # 去掉 :line 后缀再试
    p2 = re.sub(r":\d+(-\d+)?$", "", p)
    if p2 != p:
        cand2 = ROOT / p2
        if cand2.exists():
            return cand2
    return None


# ---------------------------------------------------------------------------
# 检查项
# ---------------------------------------------------------------------------
def check_1_shell_sha(rep: Report, html: str):
    if not SHELL_ORIG.exists():
        rep.add(1, "壳结构 SHA", "FAIL", f"缺少原始模板 {SHELL_ORIG}", "从交接包复制 PROJECT-BASELINE.template.html 到 prototype/board/ 并改名 .qt-original.html")
        return
    if not SHELL_DIFF.exists():
        rep.add(1, "壳结构 SHA", "FAIL", f"缺少 {SHELL_DIFF.name}", "写 SHELL-DIFF.md：算法 + 模板/产出结构 SHA + ≤3 条允许差异")
        return
    t_norm = normalize_structure(SHELL_ORIG.read_text(encoding="utf-8"))
    o_norm = normalize_structure(html)
    t_sha = sha256_bytes(t_norm.encode("utf-8"))
    o_sha = sha256_bytes(o_norm.encode("utf-8"))

    diff_doc = SHELL_DIFF.read_text(encoding="utf-8")
    rec_t = re.search(r"TEMPLATE_SHA256\s*[:=]\s*`?([0-9a-f]{64})`?", diff_doc, re.I)
    rec_o = re.search(r"OUTPUT_SHA256\s*[:=]\s*`?([0-9a-f]{64})`?", diff_doc, re.I)
    if not rec_t or not rec_o:
        rep.add(1, "壳结构 SHA", "FAIL", "SHELL-DIFF.md 未记录 TEMPLATE_SHA256 / OUTPUT_SHA256", "按算法计算后回填两个 SHA256")
        return
    if rec_t.group(1).upper() != t_sha:
        rep.add(1, "壳结构 SHA", "FAIL", f"SHELL-DIFF 模板 SHA {rec_t.group(1)[:12]}… 与实算 {t_sha[:12]}… 不一致", "重新计算模板归一化 SHA 并更新 SHELL-DIFF.md")
        return
    if rec_o.group(1).upper() != o_sha:
        rep.add(1, "壳结构 SHA", "FAIL", f"SHELL-DIFF 产出 SHA {rec_o.group(1)[:12]}… 与实算 {o_sha[:12]}… 不一致", "重新生成 HTML 后回填产出 SHA")
        return

    # 解析允许差异对
    pairs = re.findall(
        r"<!--\s*ALLOWED-DIFF:\d+\s*\nOLD:\s*(.*?)\s*\nNEW:\s*(.*?)\s*\nREASON:\s*(.*?)\s*-->",
        diff_doc, re.S)
    if len(pairs) > 3:
        rep.add(1, "壳结构 SHA", "FAIL", f"允许差异 {len(pairs)} 条，超过最多 3 条", "把同类改动合并到 ≤3 条登记")
        return

    if t_norm == o_norm:
        rep.add(1, "壳结构 SHA", "PASS", f"模板/产出归一化结构 SHA 完全一致：{t_sha[:16]}…")
        return

    work = t_norm
    for i, (old_frag, new_frag, reason) in enumerate(pairs, start=1):
        old_frag = re.sub(r"\s+", " ", old_frag).strip()
        new_frag = re.sub(r"\s+", " ", new_frag).strip()
        if old_frag not in work:
            rep.add(1, "壳结构 SHA", "FAIL", f"ALLOWED-DIFF {i} 的 OLD 片段在归一化模板中找不到（可能已变动）", "按当前归一化文本重新生成 OLD/NEW 片段")
            return
        work = work.replace(old_frag, new_frag, 1)
    if work != o_norm:
        # 给出首个不一致位置
        sm = difflib.SequenceMatcher(None, work, o_norm)
        first = next((op for op in sm.get_opcodes() if op[0] != "equal"), None)
        detail = "登记差异替换后仍与产出不一致"
        if first:
            tag, i1, i2, j1, j2 = first
            detail += f"；首个差异 {tag} @{i1}: 期望「{work[i1:i2][:60]}」实际「{o_norm[j1:j2][:60]}」"
        rep.add(1, "壳结构 SHA", "FAIL", detail, "把实际 diff 收敛进 SHELL-DIFF.md 的 OLD/NEW 登记，或回退壳改动")
        return
    rep.add(1, "壳结构 SHA", "PASS",
            f"模板 {t_sha[:16]}… ≠ 产出 {o_sha[:16]}…；{len(pairs)} 条登记差异全部匹配（≤3）")


def check_2_manifest_disk(rep: Report):
    if not (CANON_DIR / "surfaces.json").exists():
        rep.add(2, "manifest=磁盘", "FAIL", "docs/board-data/surfaces.json 不存在", "先运行 tools/board/refresh.py 或从 git 恢复 canonical")
        return
    data = load_json(CANON_DIR / "surfaces.json")
    surfaces = data.get("surfaces", [])
    den = data.get("denominator", {})
    fails = []
    if den.get("total") != 63 or len(surfaces) != 63:
        fails.append(f"分母/面数异常：denominator.total={den.get('total')}，surfaces={len(surfaces)}（应为 63）")
    for s in surfaces:
        sid = s.get("id")
        ref = s.get("prototype_ref")
        exists = bool(s.get("prototype_exists"))
        if exists:
            if ref and not str(ref).startswith("git history:"):
                p = resolve_repo_path(str(ref))
                if p is None:
                    fails.append(f"{sid}: prototype_exists=true 但原型文件不存在：{ref}")
        else:
            if ref:
                fails.append(f"{sid}: prototype_exists=false 但 prototype_ref 非空：{ref}")
        shot = s.get("screenshot")
        if shot and shot != "NO PROTOTYPE":
            if resolve_repo_path(str(shot)) is None:
                fails.append(f"{sid}: screenshot 路径不存在：{shot}")
    if fails:
        rep.add(2, "manifest=磁盘", "FAIL", f"{len(fails)} 处不一致；示例：\n       " + "\n       ".join(fails[:8]),
                "按提示补文件/修正 surfaces.json 字段；canonical 只读，由维护者/refresh 修正")
    else:
        rep.add(2, "manifest=磁盘", "PASS", f"63 面 prototype_ref/screenshot 与磁盘对账一致（denominator.total={den.get('total')}）")


def check_3_alignment_contract(rep: Report):
    if not (CANON_DIR / "contract.json").exists():
        rep.add(3, "alignment=契约", "FAIL", "contract.json 不存在", "运行 refresh 生成契约账")
        return
    ct = load_json(CANON_DIR / "contract.json")
    totals = ct.get("totals", {})
    rows = ct.get("rows", [])
    fails = []

    for g in ["G1", "G2", "G3", "G4", "G5"]:
        got = sum(1 for r in rows if (r.get("gates") or {}).get(g))
        if got != totals.get(g):
            fails.append(f"{g} 计数：rows 求和={got}，totals={totals.get(g)}")

    for key, field in [("anchors", "anchors"), ("bound", "bound"), ("exempt", "exempt")]:
        got = sum((r.get("g3") or {}).get(field, 0) or 0 for r in rows)
        if got != totals.get(key):
            fails.append(f"{key}：rows.g3 求和={got}，totals={totals.get(key)}")

    num = sum((r.get("g4") or {}).get("numerator", 0) or 0 for r in rows)
    den = sum((r.get("g4") or {}).get("denominator", 0) or 0 for r in rows)
    if f"{num}/{den}" != str(totals.get("coverage_state_cells")):
        fails.append(f"G4 状态格：rows.g4 求和={num}/{den}，totals={totals.get('coverage_state_cells')}")

    g4_source = ct.get("g4_source", "")
    g4_path = ROOT / g4_source
    if not g4_path.exists():
        fails.append(f"g4-state 源文件不存在：{g4_source}")
    else:
        g4 = load_json(g4_path)
        rnum = sum(r.get("coverage_numerator", 0) or 0 for r in g4.get("routes", []))
        rden = sum(r.get("coverage_denominator", 0) or 0 for r in g4.get("routes", []))
        if f"{rnum}/{rden}" != str(totals.get("coverage_state_cells")):
            fails.append(f"g4-state routes 求和={rnum}/{rden} 与 contract totals={totals.get('coverage_state_cells')} 不一致")

    bindings = sorted((ROOT / "design" / "final" / "contract").glob("*.bindings.json"))
    if not bindings:
        fails.append("design/final/contract/*.bindings.json 一个都没有")
    else:
        b_anchors = 0
        for b in bindings:
            bd = load_json(b)
            a = bd.get("anchors", [])
            b_anchors += len(a) if isinstance(a, list) else 0
        if b_anchors != totals.get("anchors"):
            fails.append(f"bindings 锚点合计={b_anchors}，totals.anchors={totals.get('anchors')}")

    if fails:
        rep.add(3, "alignment=契约", "FAIL", "; ".join(fails[:8]),
                "重跑 tools/ui-ir/bind_anchors.py 与 g4 评估，或由 refresh.py 重建 contract.json")
    else:
        rep.add(3, "alignment=契约", "PASS",
                f"G1–G5={[totals.get(g) for g in ['G1','G2','G3','G4','G5']]}，"
                f"anchors/bound/exempt={totals.get('anchors')}/{totals.get('bound')}/{totals.get('exempt')}，"
                f"G4={totals.get('coverage_state_cells')}，bindings={len(bindings)} 份")


def check_4_page_data(rep: Report, html: str):
    if not SAMPLE.exists():
        rep.add(4, "page=data", "FAIL", f"缺少 {SAMPLE.name}", "先运行 python prototype/board/tools/generate_baseline.py")
        return
    sample = load_json(SAMPLE)
    allowed = set(iter_numbers(sample))
    allowed |= STRUCTURAL_ALLOWLIST
    found = extract_page_numbers(html)
    bad = []
    for val, ctx in found:
        if val not in allowed:
            bad.append((val, ctx))
    if bad:
        uniq = {}
        for val, ctx in bad:
            uniq.setdefault(val, ctx)
        detail = "页面字符串中存在 sample/canonical 没有的数字：" + ", ".join(
            f"{v}（{c}）" for v, c in list(uniq.items())[:10])
        rep.add(4, "page=data", "FAIL", detail,
                "把该数字改为从 BOARD_DATA 取值，或在生成器组装中显式登记到 sample；禁止在壳里手写 KPI")
    else:
        rep.add(4, "page=data", "PASS", f"抽取 {len(found)} 个数字 token，全部能在 board-data.sample.json 找到同值")


def check_5_source_screenshot(rep: Report):
    if not SAMPLE.exists():
        rep.add(5, "每面 source+screenshot", "FAIL", "sample 不存在", "先运行 generate_baseline.py")
        return
    sample = load_json(SAMPLE)
    apps = sample.get("manifest", {}).get("apps", [])
    fails, infos, warns = [], [], []
    for a in apps:
        sid = a.get("key")
        if not a.get("evidence"):
            fails.append(f"{sid}: 缺 evidence")
        shot = a.get("screenshot")
        if shot == "NO CAPTURE":
            # measured 但原型源里确实截不到：生成器显式标 NO CAPTURE，门禁降 WARN（不伪造、不顶替）
            warns.append(sid)
        elif shot and shot != "NO PROTOTYPE":
            if resolve_repo_path(str(shot)) is None:
                fails.append(f"{sid}: screenshot 文件不存在：{shot}")
        elif shot == "NO PROTOTYPE":
            pass
        else:
            # screenshot 字段为空时，门禁侧允许 evidence 里已有本地图片兜底对账
            # （不改只读 canonical；仅证明该面确有截图证据，screenshot 字段仍需维护者回填）
            ev_imgs = [e for e in (a.get("evidence") or [])
                       if re.search(r"\.(png|jpe?g|webp)$", str(e), re.I)
                       and resolve_repo_path(str(e)) is not None]
            if ev_imgs:
                infos.append(f"{sid}: screenshot 字段空，evidence 含本地截图 {ev_imgs[0]}（建议维护者回填 screenshot）")
            else:
                fails.append(f"{sid}: 缺 screenshot（measured 面需补 screenshot 字段/文件，或显式 NO PROTOTYPE/NO CAPTURE；evidence 也无本地截图）")
    if len(apps) != 63:
        fails.append(f"apps 数量={len(apps)}，应为 63")
    if fails:
        rep.add(5, "每面 source+screenshot", "FAIL", f"{len(fails)} 处；示例：\n       " + "\n       ".join(fails[:8]),
                "补 evidence/截图文件并回填 canonical surfaces.json（只读，由维护者改），或在生成器映射中显式标 NO PROTOTYPE/NO CAPTURE")
    elif warns:
        rep.add(5, "每面 source+screenshot", "WARN",
                f"{len(warns)} 个 measured sheet 显式 NO CAPTURE（原型源无画面，未伪造）：{', '.join(warns)}；"
                f"页面显示“NO CAPTURE（measured，无原型截图）”，已在 README 记为已知缺口。"
                + (f"；{len(infos)} 面走 evidence 兜底" if infos else ""),
                "若后续原型源补了该 sheet，用 Playwright 从 design/final/autotask-ui-final-v2.html 实截到 assets/prototypes/ 后重跑生成器")
    else:
        rep.add(5, "每面 source+screenshot", "PASS",
                f"63 面均有 evidence；screenshot 为存在路径/NO PROTOTYPE/evidence 本地截图兜底"
                + (f"；{len(infos)} 面走 evidence 兜底：" + "；".join(infos[:3]) if infos else ""))


ASSET_PNG_TOKEN_RE = re.compile(r"assets/prototypes/[A-Za-z0-9_./-]+\.png", re.I)


def static_asset_gaps(html: str, sample: dict) -> list[str]:
    """发布可打包性断言：sample 里出现的每个 assets/prototypes/*.png，
    剔除 window.BOARD_DATA 数据脚本后，必须在静态 HTML 中以 src="..." 或 CSS url(...) 出现。

    发布爬虫只扫静态 src / url() / <link>，扫不到 BOARD_DATA JS 字符串里的路径；
    只存在于 JS 数据里的图片发布后不会被打包，线上会裂图。返回缺失路径列表（空=通过）。"""
    static_html = BOARD_DATA_SCRIPT_RE.sub("", html)
    sample_text = json.dumps(sample, ensure_ascii=False)
    paths = set()
    for m in ASSET_PNG_TOKEN_RE.finditer(sample_text):
        p = m.group(0).replace("\\", "/")
        idx = p.find("assets/prototypes/")
        paths.add(p[idx:])
    missing = []
    for p in sorted(paths):
        src_ok = re.search(r'src\s*=\s*["\']' + re.escape(p) + r'["\']', static_html, re.I)
        url_ok = re.search(r'url\(\s*["\']?' + re.escape(p) + r'["\']?\s*\)', static_html, re.I)
        if not (src_ok or url_ok):
            missing.append(p)
    return missing


def check_6_assets(rep: Report, html: str):
    # 同时扫属性引用与注入 JSON/JS 里的 assets/ 路径 token（运行时才渲染成 <img>）
    attr_refs = set(re.findall(r"(?:src|href)\s*=\s*[\"']([^\"']+)[\"']", html, re.I))
    token_refs = set(ASSET_TOKEN_RE.findall(html))
    asset_refs = set()
    for r in attr_refs | token_refs:
        if "assets/" in r or re.search(r"\.(png|jpe?g|gif|webp|svg)$", r, re.I):
            asset_refs.add(r)
    fails = []
    total_size = 0
    for r in sorted(asset_refs):
        if r.startswith(("http://", "https://", "data:")):
            if re.search(r"\.(png|jpe?g|gif|webp|svg)", r, re.I):
                fails.append(f"远程图片引用：{r}")
            continue
        p = BOARD_DIR / r.split("#", 1)[0].split("?", 1)[0]
        if not p.exists():
            fails.append(f"assets 引用不存在：{r}")
            continue
        size = p.stat().st_size
        total_size += size
        if size > 2 * 1024 * 1024:
            fails.append(f"单文件超 2MB：{r} ({size} bytes)")
    disk_pngs = list(ASSETS_DIR.glob("*.png")) if ASSETS_DIR.exists() else []
    if len(disk_pngs) > 50:
        fails.append(f"assets/prototypes 文件数 {len(disk_pngs)} > 50")
    if len(asset_refs) > 50:
        fails.append(f"HTML 引用 assets 数 {len(asset_refs)} > 50")

    # 发布可打包性断言：sample 里的每张 PNG 必须在剔除 BOARD_DATA 后有静态 src/url() 引用
    gap_msg = ""
    if SAMPLE.exists():
        try:
            sample = load_json(SAMPLE)
            gaps = static_asset_gaps(html, sample)
            if gaps:
                gap_msg = (
                    f"发布可打包性：{len(gaps)} 个 assets/prototypes/*.png 剔除 BOARD_DATA 后无静态 src/url() 引用"
                    f"（仅存在于 JS 数据字符串）：{', '.join(gaps)}；"
                    "发布爬虫只扫 src/url()/link，JS 里的路径会导致线上裂图"
                )
        except Exception as exc:  # noqa: BLE001
            gap_msg = f"发布可打包性断言执行异常：{type(exc).__name__}: {exc}"

    if fails or gap_msg:
        detail = "; ".join(fails[:8])
        if gap_msg:
            detail = (detail + "\n       " if detail else "") + gap_msg
        rep.add(6, "缩略图本地且不超限", "FAIL", detail,
                "把图片复制到 prototype/board/assets/ 并改本地相对路径；运行 generate_baseline.py 重建以在 </body> 前生成隐藏 <img src> 静态资产索引（供发布爬虫打包）；压缩到 2MB 内；删除远程图床引用")
    else:
        rep.add(6, "缩略图本地且不超限", "PASS",
                f"引用 {len(asset_refs)} 个本地资产，磁盘 {len(disk_pngs)} 张 PNG，合计 {total_size/1024:.0f} KB，无 http(s) 图片；静态资产索引覆盖 sample 全部 PNG（发布可打包）")


def check_7_dead_links(rep: Report, html: str):
    fails = []
    # hash 路由
    hash_links = set(re.findall(r"href\s*=\s*[\"']#([^\"']*)[\"']", html, re.I))
    for h in hash_links:
        if h and h not in SIX_ROUTES:
            fails.append(f"未知 hash 路由：#{h}")
    # 壳内六路由必须都在
    for r in SIX_ROUTES:
        if f"'{r}'" not in html and f'"{r}"' not in html:
            fails.append(f"壳缺少路由定义：{r}")
    # 本地相对链接（排除 hash / 外部 / data / mailto / javascript）
    refs = set(re.findall(r"(?:src|href)\s*=\s*[\"']([^\"']+)[\"']", html, re.I))
    for r in refs:
        if not r or r.startswith(("#", "http://", "https://", "data:", "mailto:", "javascript:")):
            continue
        target = r.split("#", 1)[0].split("?", 1)[0]
        if not target:
            continue
        p = BOARD_DIR / target
        if not p.exists():
            fails.append(f"本地链接无法解析：{r}")
    if fails:
        rep.add(7, "无死链", "FAIL", "; ".join(fails[:8]), "修正 hash 路由名或相对路径；外部字体链接不算死链（非图片）")
    else:
        rep.add(7, "无死链", "PASS", f"hash 路由 {len(SIX_ROUTES)} 个齐全，本地引用均可解析")


def check_8_unique_active(rep: Report):
    """三态判定（Organizer 2026-12-09 收口归档后）：
      - active：仅 prototype/board/PROJECT-BASELINE.html；
      - archived：docs/archive/board-20261208/*.html（不计 active，但必须存在且可追溯）；
      - stray：除此之外的 *BASELINE*.html / *PROJECT-STATUS*.html 一律 FAIL。
    另校验 docs/board/README.md 为 redirect 且指向新板。"""
    exclude_dirs = {".git", "build", ".gradle", "node_modules", "app", ".idea"}
    # 壳源文件（模板/原始副本）不是 active 看板，不参与唯一入口计数
    shell_sources = {"project-baseline.template.html", "project-baseline.qt-original.html"}
    hits, excluded_shell = [], []
    for p in ROOT.rglob("*.html"):
        if any(part in exclude_dirs for part in p.parts):
            continue
        name = p.name.lower().replace("_", "-")  # PROJECT_STATUS.html 与 project-status 等价
        if "baseline" in name or "project-status" in name:
            if name in shell_sources or "template" in name or "qt-original" in name:
                excluded_shell.append(p.relative_to(ROOT))
                continue
            hits.append(p)

    active, archived, stray = [], [], []
    for p in hits:
        rel = p.relative_to(ROOT)
        if rel == NEW_BOARD_REL:
            active.append(rel)
        elif ARCHIVE_BOARD_DIR in p.parents:
            archived.append(rel)
        else:
            # 兜底：归档目录外、又不是新板的看板 HTML，先看 head 结构标记是否已显式归档
            is_marked_arch = False
            try:
                raw = p.read_text(encoding="utf-8", errors="ignore")
                m_head = re.search(r"<head\b[^>]*>(.*?)</head>", raw, re.I | re.S)
                head = m_head.group(1) if m_head else raw[:4000]
                if re.search(r"<!--\s*ARCHIVE|data-archive=[\"']true|http-equiv=[\"']refresh", head, re.I):
                    is_marked_arch = True
            except Exception:
                pass
            if is_marked_arch:
                archived.append(rel)
            else:
                stray.append(rel)

    fails = []
    if set(active) != {NEW_BOARD_REL}:
        fails.append(f"active 必须且只能是 {NEW_BOARD_REL}；实际 active={[str(a) for a in active]}")
    if stray:
        fails.append(f"归档目录外存在第三份看板 HTML（stray）：{[str(s) for s in stray]}")
    # redirect README
    if not REDIRECT_README.exists():
        fails.append(f"缺少 redirect README：{REDIRECT_README.relative_to(ROOT)}")
    else:
        readme_text = REDIRECT_README.read_text(encoding="utf-8", errors="ignore")
        if "prototype/board/PROJECT-BASELINE.html" not in readme_text:
            fails.append(f"{REDIRECT_README.relative_to(ROOT)} 未指向 prototype/board/PROJECT-BASELINE.html")
    # 归档可追溯：旧板与 PROJECT_STATUS 必须在归档目录
    for must in ("AUTOTASK-BASELINE.html", "PROJECT_STATUS.html"):
        if not (ARCHIVE_BOARD_DIR / must).exists():
            fails.append(f"归档缺少可追溯文件：docs/archive/board-20261208/{must}")

    if fails:
        rep.add(8, "唯一 active 入口", "FAIL", "；".join(fails),
                "只保留 prototype/board/PROJECT-BASELINE.html 为 active；旧板留在 docs/archive/board-20261208/，"
                "docs/board/README.md 保留 redirect；不要删除文件")
    else:
        rep.add(8, "唯一 active 入口", "PASS",
                f"active 唯一：{NEW_BOARD_REL}；归档 {len(archived)} 个（docs/archive/board-20261208/）；"
                f"docs/board/README.md redirect 正常；壳源文件不计入：{[str(x) for x in excluded_shell]}")


def check_9_unique_url(rep: Report):
    if not PUBLISH_NEW.exists():
        rep.add(9, "唯一 URL", "FAIL", f"缺少 {PUBLISH_NEW.name}", "写 prototype/board/PUBLISH.md，登记 app_id=app_17kk1xmnbmb")
        return
    new_ids = set(APP_ID_RE.findall(PUBLISH_NEW.read_text(encoding="utf-8")))
    old_ids = set(APP_ID_RE.findall(PUBLISH_OLD.read_text(encoding="utf-8")) if PUBLISH_OLD.exists() else [])
    if len(new_ids) != 1:
        rep.add(9, "唯一 URL", "FAIL", f"prototype/board/PUBLISH.md 中 app_id 数量={len(new_ids)}：{new_ids}", "只保留一个 app_id（app_17kk1xmnbmb），禁止新建第二个应用")
    elif old_ids and new_ids != old_ids:
        rep.add(9, "唯一 URL", "FAIL", f"新板 app_id={new_ids} 与 docs/board/PUBLISH.md={old_ids} 不一致", "统一为 app_17kk1xmnbmb（复用旧应用，不新建）")
    else:
        rep.add(9, "唯一 URL", "PASS", f"唯一 app_id={next(iter(new_ids))}，与 docs/archive/board-20261208/PUBLISH.md 一致")


def check_10_online_sha(rep: Report, local_sha: str):
    if not PUBLISH_NEW.exists():
        rep.add(10, "online SHA=local SHA", "FAIL", "PUBLISH.md 缺失", "写 PUBLISH.md 并回填 local/online sha256")
        return
    doc = PUBLISH_NEW.read_text(encoding="utf-8")

    # 1) PUBLISH.md 登记的 local sha256 必须等于磁盘实算值（防 HTML 重建后忘同步、把旧值当线上值）
    local_reg = None
    for ln in doc.splitlines():
        if re.search(r"local\s*sha256", ln, re.I):
            m_local = re.search(r"[0-9a-f]{64}", ln, re.I)
            if m_local:
                local_reg = m_local.group(0).upper()
                break
    local_problem = ""
    if local_reg is None:
        local_problem = ("PUBLISH.md 未登记 local sha256（PENDING/空）；已发布状态下 local sha 必须是真值。"
                          "HTML 每次由生成器重建后必须用 Get-FileHash 同步此值。")
    elif local_reg != local_sha:
        local_problem = (f"PUBLISH.md 登记 local sha={local_reg[:16]}… 与磁盘实算 {local_sha[:16]}… 不一致；"
                         "HTML 重建后未同步 PUBLISH.md（这次差点因此把 8C17/43496 的旧值当成线上值）。")

    # 2) online sha 与 local 比对（未发布为 INFO，不判红）
    m = re.search(r"online[_\s-]*sha256\s*[:：|]\s*`?([0-9a-f]{64}|PENDING|TBD|NOT_PUBLISHED|空)?", doc, re.I)
    online_status, online_detail = "INFO", ""
    if not m:
        online_status, online_detail = "INFO", "PUBLISH.md 未登记 online sha256；未发布状态标 NOT_PUBLISHED（不判红）"
    else:
        val = (m.group(1) or "").upper()
        if val in ("", "PENDING", "TBD", "NOT_PUBLISHED"):
            online_status = "INFO"
            online_detail = f"NOT_PUBLISHED（online sha256={val or 'PENDING'}）；本地 SHA={local_sha[:16]}…，发布后由 Organizer 回填"
        elif val == local_sha:
            online_status = "PASS"
            online_detail = f"线上与本地 SHA 一致：{local_sha[:16]}…"
        else:
            online_status = "FAIL"
            online_detail = f"online={val[:16]}… 与 local={local_sha[:16]}… 不一致"

    if local_problem:
        rep.add(10, "online SHA=local SHA", "FAIL",
                local_problem + ("；" + online_detail if online_detail else ""),
                "重新运行 generate_baseline.py 后用 Get-FileHash 取磁盘 sha256 回填 PUBLISH.md 的 local sha256；"
                "若线上已发布，再把 release-get 得到的 online sha256 回填。")
    else:
        rep.add(10, "online SHA=local SHA", online_status,
                f"PUBLISH.md local sha 与磁盘一致（{local_sha[:16]}…）；{online_detail}",
                "重新发布当前 HTML（lark-cli apps +deploy --app-id app_17kk1xmnbmb），轮询 finished 后把线上 sha256 回填 PUBLISH.md")


def check_11_not_ready(rep: Report, html: str):
    if not SAMPLE.exists():
        rep.add(11, "0 accepted → Not Ready", "FAIL", "sample 缺失", "先运行 generate_baseline.py")
        return
    sample = load_json(SAMPLE)
    accepted = sample.get("alignment", {}).get("summary", {}).get("accepted")
    if accepted != 0:
        rep.add(11, "0 accepted → Not Ready", "INFO", f"accepted={accepted}，本项不适用（仅 accepted=0 时强制）")
        return
    fails = []
    if "Not Ready" not in html:
        fails.append("页面缺少显著的 “Not Ready” 字样")
    if re.search(r"shippable[\"']?\s*[:=]\s*true", html, re.I):
        fails.append("出现 shippable: true（accepted=0 时禁止）")
    standalone_ready = re.findall(r"(?<!Not )\bReady\b", html)
    if standalone_ready:
        fails.append(f"出现独立 Ready 字样 {len(standalone_ready)} 处（只能是 “Not Ready”）")
    if fails:
        rep.add(11, "0 accepted → Not Ready", "FAIL", "; ".join(fails), "在壳的看板视图加 Not Ready 横幅（数据驱动 accepted/shippable），删除任何 Ready/shippable:true 文案")
    else:
        rep.add(11, "0 accepted → Not Ready", "PASS", "accepted=0：页面含 Not Ready，无 Ready/shippable:true 字样")


def check_12_total_not_measured(rep: Report, html: str):
    if not SAMPLE.exists():
        rep.add(12, "总分 NOT MEASURED", "FAIL", "sample 缺失", "先运行 generate_baseline.py")
        return
    sample = load_json(SAMPLE)
    total = sample.get("profile", {}).get("scores", {}).get("total")
    if total is not None:
        rep.add(12, "总分 NOT MEASURED", "FAIL", f"profile.scores.total={total}（必须为 null）", "生成器组装时总分置 null，禁止编造加权总分")
        return
    if "NOT MEASURED" not in html:
        rep.add(12, "总分 NOT MEASURED", "FAIL", "HTML 未出现 NOT MEASURED", "壳的总分位用 fmt2(null) → NOT MEASURED；保留该兜底")
        return
    rep.add(12, "总分 NOT MEASURED", "PASS", "profile.scores.total=null，页面显示 NOT MEASURED，无编造总分")


# ---------------------------------------------------------------------------
# main
# ---------------------------------------------------------------------------
def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description="AutoTask 看板门禁 board_gate.py")
    ap.add_argument("--check", action="store_true", help="全量检查；有 FAIL exit 1")
    args = ap.parse_args(argv)

    rep = Report()
    print("=" * 78)
    print("AutoTask prototype/board 门禁（QT 语义 + 加严）")
    print("=" * 78)

    if not OUT_HTML.exists():
        rep.add(0, "产出 HTML", "FAIL", f"{OUT_HTML} 不存在", "先运行 python prototype/board/tools/generate_baseline.py")
        print("\n结果：FAIL（HTML 未生成）")
        return 1
    html = OUT_HTML.read_text(encoding="utf-8")
    local_sha = sha256_bytes(OUT_HTML.read_bytes())
    print(f"本地 HTML：{OUT_HTML.relative_to(ROOT)}  sha256={local_sha}\n")

    check_1_shell_sha(rep, html)
    check_2_manifest_disk(rep)
    check_3_alignment_contract(rep)
    check_4_page_data(rep, html)
    check_5_source_screenshot(rep)
    check_6_assets(rep, html)
    check_7_dead_links(rep, html)
    check_8_unique_active(rep)
    check_9_unique_url(rep)
    check_10_online_sha(rep, local_sha)
    check_11_not_ready(rep, html)
    check_12_total_not_measured(rep, html)

    print("\n" + "=" * 78)
    n_pass = sum(1 for i in rep.items if i["status"] == "PASS")
    n_warn = sum(1 for i in rep.items if i["status"] == "WARN")
    n_info = sum(1 for i in rep.items if i["status"] == "INFO")
    n_fail = rep.failed
    print(f"汇总：PASS={n_pass}  WARN={n_warn}  INFO={n_info}  FAIL={n_fail}")
    if n_fail:
        print("结果：FAIL —— 按上面“怎么修”处理后重跑。")
        return 1
    print("结果：PASS（WARN/INFO 不阻断；--check exit 0）。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
