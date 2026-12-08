#!/usr/bin/env node
/*
 * capture-html-viewport.js - capture a local HTML page at an exact CSS viewport.
 *
 * Chrome's --window-size has a ~500px minimum in headless mode, so a 390px
 * screenshot can silently be a 500px layout cropped to 390px. This script uses
 * CDP Emulation.setDeviceMetricsOverride so the page actually lays out at the
 * requested width. That distinction matters for UI evidence.
 *
 * Usage:
 *   node tools/audit/capture-html-viewport.js --url "file:///.../autotask-ui-final-v2.html?screen=home&theme=dark&dev=0" --width 390 --height 844 --out path.png
 */
const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');

function arg(name, fallback) {
  const i = process.argv.indexOf(name);
  if (i >= 0 && process.argv[i + 1]) return process.argv[i + 1];
  return fallback;
}

const url = arg('--url');
const width = Number(arg('--width', '390'));
const height = Number(arg('--height', '844'));
const out = path.resolve(arg('--out', 'html-viewport.png'));
const waitMs = Number(arg('--wait', '1600'));
const evalExpr = arg('--eval', '');
const chromePath = arg(
  '--chrome',
  process.env.CHROME_PATH || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
);

if (!url) {
  console.error('--url is required');
  process.exit(2);
}
if (!fs.existsSync(chromePath)) {
  console.error(`chrome not found: ${chromePath}`);
  process.exit(2);
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const port = 9333 + Math.floor(Math.random() * 300);
const profile = fs.mkdtempSync(path.join(require('os').tmpdir(), 'autotask-cdp-'));
const chrome = spawn(
  chromePath,
  [
    '--headless=new',
    '--disable-gpu',
    '--no-sandbox',
    '--hide-scrollbars',
    '--run-all-compositor-stages-before-draw',
    '--remote-debugging-port=' + port,
    '--user-data-dir=' + profile,
    'about:blank',
  ],
  { stdio: 'ignore', windowsHide: true }
);

async function getJson(p) {
  const res = await fetch(`http://127.0.0.1:${port}${p}`);
  if (!res.ok) throw new Error(`${p} -> HTTP ${res.status}`);
  return res.json();
}

async function waitForChrome() {
  const deadline = Date.now() + 15000;
  while (Date.now() < deadline) {
    try {
      return await getJson('/json/version');
    } catch {
      await sleep(200);
    }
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

(async () => {
  let cdp;
  try {
    await waitForChrome();
    const target = await fetch(`http://127.0.0.1:${port}/json/new?about:blank`, { method: 'PUT' }).then((r) => r.json());
    cdp = await connect(target.webSocketDebuggerUrl);
    await cdp.send('Page.enable');
    await cdp.send('Emulation.setDeviceMetricsOverride', {
      width,
      height,
      deviceScaleFactor: 1,
      mobile: true,
      screenWidth: width,
      screenHeight: height,
    });
    await cdp.send('Page.navigate', { url });
    await sleep(waitMs);
    if (evalExpr) {
      const evalResult = await cdp.send('Runtime.evaluate', {
        expression: evalExpr,
        awaitPromise: true,
        returnByValue: true,
      });
      if (evalResult.exceptionDetails) {
        throw new Error(`--eval failed: ${evalResult.exceptionDetails.text || 'exception'}`);
      }
      await sleep(400);
    }
    const shot = await cdp.send('Page.captureScreenshot', {
      format: 'png',
      fromSurface: true,
      captureBeyondViewport: false,
    });
    fs.mkdirSync(path.dirname(out), { recursive: true });
    fs.writeFileSync(out, Buffer.from(shot.data, 'base64'));
    const dims = await cdp.send('Runtime.evaluate', {
      expression: 'JSON.stringify({innerWidth,innerHeight,devicePixelRatio})',
      returnByValue: true,
    });
    const viewport = JSON.parse(dims.result.value);
    if (viewport.innerWidth !== width || viewport.innerHeight !== height) {
      throw new Error(
        `viewport mismatch: requested ${width}x${height}, got ${viewport.innerWidth}x${viewport.innerHeight}`
      );
    }
    console.log(`captured ${width}x${height} -> ${out}`);
    console.log(`viewport ${dims.result.value}`);
  } finally {
    if (cdp) cdp.close();
    chrome.kill();
  }
})().catch((err) => {
  console.error(err.stack || err.message);
  chrome.kill();
  process.exit(1);
});
