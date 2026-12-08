# -*- coding: utf-8 -*-
"""从唯一原型源 design/final/autotask-ui-final-v2.html 真实截取 4 个 measured 但无截图的 sheet。
1440 宽 viewport；调用原型自带全局函数打开 sheet → 断言可见/有内容 → 截图。
产物：
  prototype/board/assets/prototypes/sheet-<id>.png   （看板本地缩略图，门禁 check6 校验）
  EVIDENCE/2026-12-09/shell/sheets/sheet-<id>.png    （证据同步副本）
  EVIDENCE/2026-12-09/shell/sheet-captures.json      （捕获清单 + 断言）
不伪造、不拿别的图顶替；任一 sheet 截不到则在 manifest 标 ok=false（后续生成器走 NO CAPTURE 兜底）。
"""
import json, shutil, pathlib, sys
from playwright.sync_api import sync_playwright

ROOT = pathlib.Path(r"C:\Users\Administrator\Desktop\automation\repos\autotask")
SRC = ROOT / "design" / "final" / "autotask-ui-final-v2.html"
ASSETS = ROOT / "prototype" / "board" / "assets" / "prototypes"
EVID = ROOT / "EVIDENCE" / "2026-12-09" / "shell" / "sheets"
EVID.mkdir(parents=True, exist_ok=True)
ASSETS.mkdir(parents=True, exist_ok=True)

CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
FILE_URL = SRC.as_uri()

# id -> (打开 sheet 的 JS 表达式, 期望标题片段)
SHEETS = [
    ("sheet-pack-detail",
     "openPack('daily')",
     "日常效率"),
    ("sheet-task-more",
     "openTaskMore()",
     "任务操作"),
    ("sheet-delete-confirm",
     "openConfirm('删除任务','删除后不可恢复；运行历史会保留 7 天。','删除','danger',function(){})",
     "删除任务"),
    ("sheet-signal-test",
     "openSignalTest()",
     "发送测试信号"),
]

results = []
with sync_playwright() as p:
    browser = p.chromium.launch(executable_path=CHROME, headless=True,
                                args=["--no-sandbox", "--disable-gpu", "--force-device-scale-factor=1"])
    page = browser.new_page(viewport={"width": 1440, "height": 1000}, device_scale_factor=1)
    console_errors = []
    page.on("console", lambda m: console_errors.append(m.text) if m.type == "error" else None)
    page.on("pageerror", lambda e: console_errors.append(str(e)))
    page.goto(FILE_URL, wait_until="load", timeout=30000)
    page.wait_for_function("typeof openSignalTest === 'function' && typeof openPack === 'function'", timeout=10000)
    page.wait_for_timeout(500)

    for sid, call, expect_title in SHEETS:
        rec = {"id": sid, "ok": False, "file": None, "bytes": 0, "title": None,
               "box": None, "body_len": 0, "error": None}
        try:
            page.evaluate(call)
            page.wait_for_selector("#sheet.show", state="visible", timeout=6000)
            page.wait_for_timeout(450)  # 等过渡/渲染
            title = page.evaluate("document.getElementById('sheetTitle').textContent")
            body_len = page.evaluate("document.getElementById('sheetBody').innerText.length")
            box = page.evaluate("""() => { const r=document.getElementById('sheet').getBoundingClientRect();
                return {x:r.x,y:r.y,width:r.width,height:r.height}; }""")
            assert expect_title in (title or ""), f"标题不符：{title!r} 期望含 {expect_title!r}"
            assert body_len > 20, f"sheetBody 内容过短：{body_len}"
            assert box["width"] > 200 and box["height"] > 120, f"sheet 尺寸异常：{box}"
            out_name = f"{sid}.png"
            asset_path = ASSETS / out_name
            page.screenshot(path=str(asset_path), full_page=False)
            size = asset_path.stat().st_size
            assert size > 12000, f"截图过小疑似空白：{size}B"
            evid_path = EVID / out_name
            shutil.copyfile(asset_path, evid_path)
            rec.update(ok=True, file=f"prototype/board/assets/prototypes/{out_name}",
                       bytes=size, title=title, box=box, body_len=body_len)
            print(f"[OK] {sid} title={title!r} {box['width']:.0f}x{box['height']:.0f} {size}B")
        except Exception as e:
            rec["error"] = f"{type(e).__name__}: {e}"
            print(f"[FAIL] {sid}: {rec['error']}")
        finally:
            try:
                page.evaluate("typeof closeSheet === 'function' && closeSheet()")
                page.wait_for_timeout(250)
            except Exception:
                pass
        results.append(rec)

    browser.close()

manifest = {
    "source": "design/final/autotask-ui-final-v2.html",
    "viewport": {"width": 1440, "height": 1000, "device_scale_factor": 1},
    "chrome": CHROME,
    "console_errors": console_errors,
    "sheets": results,
    "all_ok": all(r["ok"] for r in results),
}
(EVID.parent / "sheet-captures.json").write_text(
    json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
print("ALL_OK =", manifest["all_ok"], "| console_errors =", len(console_errors))
sys.exit(0 if manifest["all_ok"] else 2)
