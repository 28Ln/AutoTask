#!/usr/bin/env node
/*
 * Validate the AutoTask icon map against the prototype, app drawables and
 * the design starter. Fails on missing mapping, missing file, stale hash,
 * duplicate symbol/drawable, or non-token vector size.
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const root = process.cwd();
const mapPath = path.join(root, 'design', 'final', 'icon-map.json');
const mdPath = path.join(root, 'design', 'final', 'ICON_MAP.md');
const prototypePath = path.join(root, 'design', 'final', 'autotask-ui-final-v2.html');
const appDir = path.join(root, 'app', 'src', 'main', 'res', 'drawable');
const designDir = path.join(root, 'design', 'final', 'android', 'res', 'drawable');

function sha256(file) {
  return crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');
}
function fail(msg) {
  console.error(`FAIL ${msg}`);
  process.exitCode = 1;
}

if (!fs.existsSync(mapPath)) fail(`missing ${mapPath}`);
const map = JSON.parse(fs.readFileSync(mapPath, 'utf8'));
const entries = map.symbols || [];
if (entries.length !== 39) fail(`expected 39 symbols, got ${entries.length}`);

const symbols = new Set();
const drawables = new Set();
for (const entry of entries) {
  if (!entry.symbol || !entry.drawable) fail(`invalid entry ${JSON.stringify(entry)}`);
  if (symbols.has(entry.symbol)) fail(`duplicate symbol ${entry.symbol}`);
  if (drawables.has(entry.drawable)) fail(`duplicate drawable ${entry.drawable}`);
  symbols.add(entry.symbol);
  drawables.add(entry.drawable);

  for (const dir of [appDir, designDir]) {
    const file = path.join(dir, `${entry.drawable}.xml`);
    if (!fs.existsSync(file)) {
      fail(`missing ${file}`);
      continue;
    }
    const hash = sha256(file);
    if (entry.sha256 && entry.sha256 !== hash) {
      fail(`stale hash ${entry.symbol} in ${dir}`);
    }
    const xml = fs.readFileSync(file, 'utf8');
    if (!xml.includes('android:width="24dp"') || !xml.includes('android:height="24dp"')) {
      fail(`non-token vector size ${file}`);
    }
  }
}

for (const nav of map.bottomNav || []) {
  const a = path.join(appDir, `${nav.drawable}.xml`);
  const d = path.join(designDir, `${nav.drawable}.xml`);
  if (!fs.existsSync(a) || !fs.existsSync(d)) {
    fail(`bottom nav missing ${nav.drawable}`);
  } else if (sha256(a) !== sha256(d)) {
    fail(`bottom nav byte mismatch ${nav.drawable}`);
  }
}

if (!fs.existsSync(mdPath)) {
  fail(`missing ${mdPath}`);
} else {
  const md = fs.readFileSync(mdPath, 'utf8');
  for (const entry of entries) {
    if (!md.includes(entry.symbol) || !md.includes(entry.drawable)) {
      fail(`ICON_MAP.md missing ${entry.symbol}/${entry.drawable}`);
    }
  }
}

if (!fs.existsSync(prototypePath)) {
  fail(`missing ${prototypePath}`);
} else {
  const html = fs.readFileSync(prototypePath, 'utf8');
  for (const symbol of symbols) {
    if (!html.includes(`href="#${symbol}"`)) {
      fail(`prototype no longer references ${symbol}`);
    }
  }
}

if (!process.exitCode) {
  console.log(`PASS icon map: ${entries.length} symbols, 4 bottom-nav byte checks, app/design hashes`);
}
