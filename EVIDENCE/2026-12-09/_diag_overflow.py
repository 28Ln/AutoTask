# -*- coding: utf-8 -*-
import pathlib
from playwright.sync_api import sync_playwright
ROOT = pathlib.Path(r"C:\Users\Administrator\Desktop\automation\repos\autotask")
URL = (ROOT / "prototype/board/PROJECT-BASELINE.html").as_uri()
CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
CASES = [("board",1440),("prototypes",1440),("board",390),("prototypes",390),("governance",390),("chain",390)]
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=CHROME, headless=True, args=["--no-sandbox"])
    for route,w in CASES:
        pg = b.new_page(viewport={"width":w,"height":900})
        pg.goto(f"{URL}#{route}", wait_until="load")
        pg.wait_for_timeout(700)
        pg.evaluate("""async()=>{for(let y=0;y<=document.documentElement.scrollHeight;y+=400){window.scrollTo(0,y);await new Promise(r=>setTimeout(r,50));}window.scrollTo(0,0);}""")
        pg.wait_for_timeout(200)
        bad = pg.evaluate("""() => {
          const vw = document.documentElement.clientWidth;
          const out=[];
          document.querySelectorAll('*').forEach(el=>{
            const r=el.getBoundingClientRect();
            if(r.width>0 && (r.right > vw+1 || r.left < -1)){
              out.push({tag:el.tagName, cls:(el.className&&el.className.baseVal!==undefined?el.className.baseVal:String(el.className)).slice(0,60),
                        left:Math.round(r.left), right:Math.round(r.right), w:Math.round(r.width),
                        txt:(el.innerText||'').slice(0,50).replace(/\\n/g,' ')});
            }
          });
          return out.slice(0,12);
        }""")
        print(f"\n=== {route} @{w} clientWidth={w} overflow={pg.evaluate('document.documentElement.scrollWidth-document.documentElement.clientWidth')} ===")
        for x in bad:
            print(f"  <{x['tag']} class='{x['cls']}'> L={x['left']} R={x['right']} W={x['w']} txt={x['txt']!r}")
        pg.close()
    b.close()
