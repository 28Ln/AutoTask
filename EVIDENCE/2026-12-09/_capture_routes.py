# -*- coding: utf-8 -*-
"""AutoTask 看板 6 路由 × 2 视口 = 12 张 headless Chrome 截图 + 断言 json。

断言（每张）：
  1. 0 console error / 0 pageerror；
  2. 0 裂图（所有 <img> naturalWidth>0；先滚动触发 loading=lazy）；
  3. 无横向溢出（documentElement.scrollWidth <= clientWidth + 1）。
截图：EVIDENCE/2026-12-09/shell/<route>-<width>.png
断言：EVIDENCE/2026-12-09/shell/assertions.json
另记录本地 HTML sha256（online 留 PENDING，由 Organizer 发布后回填）。
"""
import json, hashlib, pathlib, sys
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(r"C:\Users\Administrator\Desktop\automation\repos\autotask")
HTML = ROOT / "prototype" / "board" / "PROJECT-BASELINE.html"
OUT = ROOT / "EVIDENCE" / "2026-12-09" / "shell"
OUT.mkdir(parents=True, exist_ok=True)
CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
URL = HTML.as_uri()
ROUTES = ["board", "prototypes", "contract", "governance", "chain", "pulse"]
VIEWPORTS = [{"name": "1440", "width": 1440, "height": 1000},
             {"name": "390", "width": 390, "height": 844}]

local_sha = hashlib.sha256(HTML.read_bytes()).hexdigest().upper()
records = []
all_pass = True

with sync_playwright() as p:
    browser = p.chromium.launch(executable_path=CHROME, headless=True,
                                args=["--no-sandbox", "--disable-gpu", "--force-device-scale-factor=1"])
    for vp in VIEWPORTS:
        context = browser.new_context(viewport={"width": vp["width"], "height": vp["height"]},
                                      device_scale_factor=1)
        # 屏蔽 file:// 下 Chrome 自动请求 favicon 产生的无害 console error
        context.route("**/favicon.ico", lambda route: route.fulfill(status=204))
        page = context.new_page()
        console_errors, page_errors = [], []
        page.on("console", lambda m: console_errors.append(m.text) if m.type == "error" else None)
        page.on("pageerror", lambda e: page_errors.append(str(e)))

        for route in ROUTES:
            rec = {"route": route, "viewport": vp["name"], "file": None,
                   "console_errors": [], "page_errors": [], "broken_images": [],
                   "overflow_px": None, "passed": False}
            try:
                page.goto(f"{URL}#{route}", wait_until="load", timeout=30000)
                page.wait_for_function(
                    "() => { const r=document.getElementById('view-root'); return r && r.children.length>0; }",
                    timeout=10000)
                page.wait_for_timeout(500)
                # 滚动到底再回顶，触发 loading=lazy 缩略图
                page.evaluate("""async () => {
                    const h = document.documentElement.scrollHeight;
                    for (let y=0; y<=h; y+=400){ window.scrollTo(0,y); await new Promise(r=>setTimeout(r,60)); }
                    window.scrollTo(0,0); await new Promise(r=>setTimeout(r,200));
                }""")
                page.wait_for_timeout(300)

                # 裂图
                imgs = page.evaluate("""() => Array.from(document.images).map(i => ({
                    src: i.currentSrc || i.src, naturalWidth: i.naturalWidth, complete: i.complete }))""")
                broken = [im["src"] for im in imgs if not im["naturalWidth"]]
                # 横向溢出
                overflow = page.evaluate(
                    "() => document.documentElement.scrollWidth - document.documentElement.clientWidth")
                rec["broken_images"] = broken
                rec["overflow_px"] = overflow
                rec["console_errors"] = console_errors[:]
                rec["page_errors"] = page_errors[:]

                shot = OUT / f"{route}-{vp['name']}.png"
                page.screenshot(path=str(shot), full_page=False)
                rec["file"] = f"EVIDENCE/2026-12-09/shell/{shot.name}"

                ok = (not console_errors and not page_errors and not broken and overflow <= 1)
                rec["passed"] = ok
                all_pass = all_pass and ok
                print(f"[{'PASS' if ok else 'FAIL'}] {route:11s} {vp['name']:>4s} "
                      f"imgs={len(imgs)} broken={len(broken)} overflow={overflow}px "
                      f"console={len(console_errors)} pageerr={len(page_errors)} -> {shot.name}")
                if broken:
                    print("       broken:", broken[:3])
                if console_errors:
                    print("       console:", console_errors[:3])
            except Exception as e:
                rec["console_errors"] = console_errors[:]
                rec["page_errors"] = page_errors[:]
                rec["error"] = f"{type(e).__name__}: {e}"
                all_pass = False
                print(f"[ERROR] {route} {vp['name']}: {rec['error']}")
            records.append(rec)
        context.close()
    browser.close()

assertions = {
    "generated_at": "2026-12-09",
    "source_html": "prototype/board/PROJECT-BASELINE.html",
    "local_sha256": local_sha,
    "online_sha256": "PENDING（Organizer 发布后回填 prototype/board/PUBLISH.md）",
    "chrome": CHROME,
    "viewports": [v["name"] for v in VIEWPORTS],
    "routes": ROUTES,
    "total_shots": len(records),
    "all_passed": all_pass,
    "assertion_rules": [
        "console error = 0",
        "img naturalWidth > 0（0 裂图）",
        "documentElement.scrollWidth <= clientWidth + 1（无横向溢出）",
    ],
    "shots": records,
}
(OUT / "assertions.json").write_text(json.dumps(assertions, ensure_ascii=False, indent=2) + "\n",
                                     encoding="utf-8")
print(f"\nTOTAL={len(records)} ALL_PASS={all_pass} local_sha256={local_sha}")
print("assertions ->", OUT / "assertions.json")
sys.exit(0 if all_pass else 1)
