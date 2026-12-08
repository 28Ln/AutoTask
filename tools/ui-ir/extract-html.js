#!/usr/bin/env node
/*
 * extract-html.js - turn a rendered prototype page into AutoTask UI IR v1.
 *
 * This is the HTML side of the bridge. It does not compare anything; it emits
 * a platform-neutral snapshot that the Android extractor can be diffed against.
 */
const fs = require('fs');
const path = require('path');
const os = require('os');
const { spawn } = require('child_process');

function arg(name, fallback) {
  const i = process.argv.indexOf(name);
  if (i >= 0 && process.argv[i + 1]) return process.argv[i + 1];
  return fallback;
}
const repo = path.resolve(__dirname, '..', '..');
const contractPath = path.resolve(repo, arg('--contract', 'design/final/contract/home.contract.json'));
const url = arg('--url');
const width = Number(arg('--width', '390'));
const height = Number(arg('--height', '844'));
const screenState = arg('--state', 'empty');
const dataFixture = arg('--fixture', '0-tasks');
const theme = arg('--theme', 'dark');
const out = path.resolve(repo, arg('--out', 'docs/audit/evidence/1to1/2026-12-04/ir/html-home-empty-390.json'));
const chromePath = arg('--chrome', process.env.CHROME_PATH || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe');

if (!url) {
  console.error('--url is required');
  process.exit(2);
}
const contract = JSON.parse(fs.readFileSync(contractPath, 'utf8'));

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const port = 9600 + Math.floor(Math.random() * 300);
const profile = fs.mkdtempSync(path.join(os.tmpdir(), 'autotask-ir-'));
const chrome = spawn(chromePath, [
  '--headless=new',
  '--disable-gpu',
  '--no-sandbox',
  '--hide-scrollbars',
  '--remote-debugging-port=' + port,
  '--user-data-dir=' + profile,
  'about:blank',
], { stdio: 'ignore', windowsHide: true });

async function getJson(p) {
  const res = await fetch(`http://127.0.0.1:${port}${p}`);
  if (!res.ok) throw new Error(`${p} -> HTTP ${res.status}`);
  return res.json();
}
async function waitForChrome() {
  const deadline = Date.now() + 15000;
  while (Date.now() < deadline) {
    try { return await getJson('/json/version'); } catch { await sleep(200); }
  }
  throw new Error('Chrome DevTools endpoint did not become ready');
}
function connect(wsUrl) {
  return new Promise((resolve, reject) => {
    const ws = new WebSocket(wsUrl);
    const pending = new Map();
    let nextId = 1;
    ws.onopen = () => resolve({
      send(method, params = {}) {
        return new Promise((res, rej) => {
          const id = nextId++;
          pending.set(id, { res, rej });
          ws.send(JSON.stringify({ id, method, params }));
        });
      },
      close() { ws.close(); },
    });
    ws.onerror = (e) => reject(new Error('WebSocket error: ' + e.message));
    ws.onmessage = (event) => {
      const msg = JSON.parse(event.data);
      if (!msg.id || !pending.has(msg.id)) return;
      const { res, rej } = pending.get(msg.id);
      pending.delete(msg.id);
      if (msg.error) rej(new Error(`${msg.error.code}: ${msg.error.message}`));
      else res(msg.result);
    };
  });
}

const pageFn = `(() => {
  const contract = ${JSON.stringify(contract)};
  const sectionDefs = contract.order || [];
  // Viewport clip: a UIAutomator dump only contains nodes whose bounds intersect the
  // screen, so HTML scroll content below the fold must not count as visible either.
  // Without this, a long list's scrollHeight is compared against the Android viewport.
  const vw = innerWidth, vh = innerHeight;
  const clipRect = (r, el) => {
    let x1 = Math.max(0, r.x), y1 = Math.max(0, r.y);
    let x2 = Math.min(vw, r.x + r.width), y2 = Math.min(vh, r.y + r.height);
    // Clip only to ancestors that actually scroll (overflow auto/scroll). Do NOT
    // clip to overflow:hidden layout wrappers such as .app — that would collapse
    // every in-viewport rect to zero and mark the whole page invisible.
    let p = el ? el.parentElement : null;
    while (p && p !== document.body && p !== document.documentElement) {
      const cs = getComputedStyle(p);
      const scrollY = /(auto|scroll)/.test(cs.overflowY);
      const scrollX = /(auto|scroll)/.test(cs.overflowX);
      if (scrollY || scrollX) {
        const pr = p.getBoundingClientRect();
        if (scrollY) { y1 = Math.max(y1, pr.y); y2 = Math.min(y2, pr.y + pr.height); }
        if (scrollX) { x1 = Math.max(x1, pr.x); x2 = Math.min(x2, pr.x + pr.width); }
      }
      p = p.parentElement;
    }
    if (x2 - x1 <= 0.5 || y2 - y1 <= 0.5) return null;
    return { x: x1, y: y1, w: x2 - x1, h: y2 - y1 };
  };
  const visible = (el) => {
    if (!el) return false;
    if (el.closest('.st-hidden')) return false;
    const cs = getComputedStyle(el);
    if (cs.display === 'none' || cs.visibility === 'hidden' || Number(cs.opacity) === 0) return false;
    const r = el.getBoundingClientRect();
    return !!clipRect(r, el);
  };
  const directText = (el) => {
    const parts = [];
    for (const n of el.childNodes) {
      if (n.nodeType === Node.TEXT_NODE) parts.push(n.textContent);
    }
    return parts.join(' ').replace(/\\s+/g, ' ').trim();
  };
  const hex = (value) => {
    if (!value || value === 'rgba(0, 0, 0, 0)' || value === 'transparent') return null;
    const m = String(value).match(/rgba?\\((\\d+),\\s*(\\d+),\\s*(\\d+)/);
    if (!m) return value;
    return '#' + [m[1], m[2], m[3]].map((n) => Number(n).toString(16).padStart(2, '0')).join('');
  };
  const union = (rects) => {
    if (!rects.length) return null;
    const x1 = Math.min(...rects.map((r) => r.x));
    const y1 = Math.min(...rects.map((r) => r.y));
    const x2 = Math.max(...rects.map((r) => r.x + r.w));
    const y2 = Math.max(...rects.map((r) => r.y + r.h));
    return { x: Math.round(x1), y: Math.round(y1), w: Math.round(x2 - x1), h: Math.round(y2 - y1) };
  };
  const containerBottom = (el) => {
    let p = el ? el.parentElement : null;
    while (p && p !== document.body && p !== document.documentElement) {
      const cs = getComputedStyle(p);
      if (/(auto|scroll)/.test(cs.overflowY)) {
        return p.getBoundingClientRect().bottom;
      }
      p = p.parentElement;
    }
    return vh;
  };
  const sections = sectionDefs.map((def) => {
    const roots = def.htmlSelector ? [...document.querySelectorAll(def.htmlSelector)] : [];
    const nodes = [];
    const texts = new Set();
    const fontSizes = new Set();
    const colors = new Set();
    const touches = [];
    const rects = [];
    const walk = (el, depth) => {
      if (depth > 28) return;
      const cs = getComputedStyle(el);
      const r = el.getBoundingClientRect();
      const isVisible = visible(el);
      if (isVisible) {
        const cr = clipRect(r, el);
        rects.push({ x: cr.x, y: cr.y, w: cr.w, h: cr.h });
        const t = directText(el);
        if (t) {
          texts.add(t);
          fontSizes.add(Math.round(parseFloat(cs.fontSize) * 10) / 10);
        }
        const c = hex(cs.color); if (c) colors.add(c);
        const bg = hex(cs.backgroundColor); if (bg) colors.add(bg);
        const id = el.id || null;
        const cls = [...el.classList].join('.');
        const tag = el.tagName.toLowerCase();
        const isTouch = el.matches('button,[role="button"],.iconbtn,.quick,.metric,.health-row,.inbox-strip,.rowswitch,.gtoggle');
        if (isTouch) {
          // A target partially cut by the viewport or a scroll container cannot be
          // sized honestly; mark it clipped and do not count it as a 48dp failure.
          const clipped = Math.round(cr.w) !== Math.round(r.width) || Math.round(cr.h) !== Math.round(r.height);
          touches.push({
            id,
            class: cls || null,
            tag,
            text: t || null,
            w: Math.round(cr.w),
            h: Math.round(cr.h),
            clipped,
            under48: !clipped && (Math.round(cr.w) < 48 || Math.round(cr.h) < 48)
          });
        }
        nodes.push({
          tag,
          id,
          class: cls || null,
          text: t || null,
          rect: { x: Math.round(cr.x), y: Math.round(cr.y), w: Math.round(cr.w), h: Math.round(cr.h) },
          style: {
            fontSize: cs.fontSize,
            lineHeight: cs.lineHeight,
            color: hex(cs.color),
            background: hex(cs.backgroundColor),
            borderRadius: cs.borderRadius,
            padding: cs.padding,
            margin: cs.margin,
            gap: cs.gap,
            display: cs.display
          }
        });
      }
      for (const child of el.children) walk(child, depth + 1);
    };
    for (const root of roots) walk(root, 0);
    const secBounds = union(rects);
    // A scroll region whose last visible content is cut by its scroll container
    // (or the viewport) has a chrome-dependent height, not a layout fact.
    const cb = roots.length ? Math.min(...roots.map(containerBottom)) : vh;
    const clippedBottom = !!(secBounds && secBounds.y + secBounds.h >= Math.min(cb, vh) - 1);
    return {
      id: def.id,
      role: def.component || def.id,
      present: roots.length > 0,
      visible: roots.some(visible),
      bounds: secBounds,
      clippedBottom,
      nodeCount: nodes.length,
      texts: [...texts],
      fontSizes: [...fontSizes].sort((a, b) => a - b),
      colors: [...colors],
      touchTargets: touches,
      declaredVisibility: null,
      runtimeStateUnknown: false,
      meta: {
        selector: def.htmlSelector || null,
        rootCount: roots.length,
        rootTags: roots.map((r) => r.tagName.toLowerCase() + (r.id ? '#' + r.id : '') + (r.className ? '.' + String(r.className).trim().replace(/\\s+/g, '.') : ''))
      }
    };
  });
  return {
    schema: 'autotask.ui-ir/v1',
    platform: 'html',
    route: (document.querySelector('.screen.active') || {}).id || null,
    screenState: ${JSON.stringify(screenState)},
    dataFixture: ${JSON.stringify(dataFixture)},
    theme: ${JSON.stringify(theme)},
    viewport: { w: innerWidth, h: innerHeight, unit: 'px' },
    fontScale: 1,
    source: location.href,
    generatedAt: new Date().toISOString(),
    sections
  };
})()`;

(async () => {
  let cdp;
  try {
    if (!fs.existsSync(chromePath)) throw new Error(`chrome not found: ${chromePath}`);
    await waitForChrome();
    const target = await fetch(`http://127.0.0.1:${port}/json/new?about:blank`, { method: 'PUT' }).then((r) => r.json());
    cdp = await connect(target.webSocketDebuggerUrl);
    await cdp.send('Page.enable');
    await cdp.send('Emulation.setDeviceMetricsOverride', {
      width, height, deviceScaleFactor: 1, mobile: true, screenWidth: width, screenHeight: height,
    });
    await cdp.send('Page.navigate', { url });
    await sleep(3000);
    const result = await cdp.send('Runtime.evaluate', {
      expression: pageFn, returnByValue: true, awaitPromise: true,
    });
    if (result.exceptionDetails) throw new Error(result.exceptionDetails.text || 'page evaluation failed');
    const ir = result.result.value;
    ir.viewport = { w: width, h: height, unit: 'px' };
    fs.mkdirSync(path.dirname(out), { recursive: true });
    fs.writeFileSync(out, JSON.stringify(ir, null, 2) + '\n', 'utf8');
    console.log(`wrote ${path.relative(repo, out)}  sections=${ir.sections.length}  viewport=${ir.viewport.w}x${ir.viewport.h}`);
    for (const s of ir.sections) {
      console.log(`${s.visible ? 'VISIBLE' : 'hidden '} ${s.id.padEnd(12)} nodes=${String(s.nodeCount).padStart(3)} texts=${s.texts.length} fonts=${s.fontSizes.join(',') || '-'}`);
    }
  } finally {
    if (cdp) cdp.close();
    chrome.kill();
  }
})().catch((err) => {
  console.error(err.stack || err.message);
  chrome.kill();
  process.exit(1);
});
