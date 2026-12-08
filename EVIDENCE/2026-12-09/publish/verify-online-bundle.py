import asyncio, json
from playwright.async_api import async_playwright
URL = "file:///C:/Users/Administrator/AppData/Local/Temp/qt-board-export2/unz/index.html"
async def main():
    async with async_playwright() as p:
        b = await p.chromium.launch(args=["--headless=new"], executable_path=r"C:\Program Files\Google\Chrome\Application\chrome.exe")
        pg = await b.new_page(viewport={"width":1440,"height":1000})
        errs=[]
        pg.on("console", lambda m: errs.append(m.text) if m.type=="error" else None)
        await pg.goto(URL); await pg.wait_for_timeout(1200)
        await pg.evaluate("window.scrollTo(0, document.body.scrollHeight)"); await pg.wait_for_timeout(800)
        stats = await pg.evaluate("""() => {
          const imgs=[...document.images];
          return {total: imgs.length,
                  broken: imgs.filter(i=>i.complete && i.naturalWidth===0).map(i=>i.getAttribute('src')),
                  hiddenIdx: document.querySelectorAll('#asset-index img').length,
                  title: document.title, brand: (document.getElementById('brand-name')||{}).textContent,
                  notReady: document.body.innerText.includes('Not Ready'),
                  notMeasured: document.body.innerText.includes('NOT MEASURED'),
                  overflow: document.documentElement.scrollWidth - document.documentElement.clientWidth}
        }""")
        for r in ["board","prototypes","contract","governance","chain","pulse"]:
            await pg.evaluate(f"location.hash='#{r}'"); await pg.wait_for_timeout(250)
        print(json.dumps({**stats, "console_errors": errs[:5]}, ensure_ascii=False, indent=1))
        await b.close()
asyncio.run(main())
