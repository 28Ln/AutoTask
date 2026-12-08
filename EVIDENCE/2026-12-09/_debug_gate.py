# -*- coding: utf-8 -*-
import re, pathlib, sys
sys.path.insert(0, str(pathlib.Path("prototype/board/tools").resolve()))
import board_gate as g

html = pathlib.Path("prototype/board/PROJECT-BASELINE.html").read_text(encoding="utf-8")
t = g.STYLE_RE.sub("", html)
t = g.BOARD_DATA_SCRIPT_RE.sub("", t)
for js in g.SCRIPT_RE.findall(t):
    for lit in g.JS_STRING_LIT_RE.findall(js):
        for m in g.NUM_RE.finditer(lit):
            if float(m.group(0)) in (120.0, -1.0):
                print("BAD NUM", m.group(0))
                print("LITERAL:", repr(lit[:300]))
                print("-" * 60)

# check8 debug
ROOT = g.ROOT
exclude_dirs = {".git", "build", ".gradle", "node_modules", "app", ".idea"}
shell_sources = {"project-baseline.template.html", "project-baseline.qt-original.html"}
for p in ROOT.rglob("*.html"):
    if any(part in exclude_dirs for part in p.parts):
        continue
    name = p.name.lower()
    if "baseline" in name or "project-status" in name:
        rel = p.relative_to(ROOT)
        excluded = name in shell_sources or "template" in name or "qt-original" in name
        head = p.read_text(encoding="utf-8", errors="ignore")[:200000]
        arch = ("archive" in p.parts) or ("archive" in p.name.lower()) or bool(
            re.search(r"ARCHIVE|http-equiv=[\"']refresh|data-archive=[\"']true", head, re.I))
        print(f"HIT excluded={excluded} archived={arch} rel={rel}")
