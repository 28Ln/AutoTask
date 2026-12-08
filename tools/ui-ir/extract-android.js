#!/usr/bin/env node
/*
 * extract-android.js - turn Android Views XML + resources into AutoTask UI IR v1.
 *
 * This is a static snapshot: it resolves @string/@dimen/@color/@style and
 * declared layout params. It cannot know runtime visibility (for example the
 * empty card is visibility="gone" in XML but VISIBLE when tasks.isEmpty()).
 * Those fields are marked runtimeStateUnknown instead of guessed.
 */
const fs = require('fs');
const path = require('path');

function arg(name, fallback) {
  const i = process.argv.indexOf(name);
  if (i >= 0 && process.argv[i + 1]) return process.argv[i + 1];
  return fallback;
}
const repo = path.resolve(__dirname, '..', '..');
const contractPath = path.resolve(repo, arg('--contract', 'design/final/contract/home.contract.json'));
const layoutPath = path.resolve(repo, arg('--layout', 'app/src/main/res/layout/fragment_workbench.xml'));
const stringsPath = path.resolve(repo, arg('--strings', 'app/src/main/res/values/strings_autotask.xml'));
const dimensPath = path.resolve(repo, arg('--dimens', 'app/src/main/res/values/dimens_autotask.xml'));
const colorsPath = path.resolve(repo, arg('--colors', 'app/src/main/res/values/colors_autotask.xml'));
const nightColorsPath = path.resolve(repo, arg('--night-colors', 'app/src/main/res/values-night/colors_autotask.xml'));
const stylesPath = path.resolve(repo, arg('--styles', 'app/src/main/res/values/styles_autotask.xml'));
const screenState = arg('--state', 'normal');
const dataFixture = arg('--fixture', '0-tasks');
const theme = arg('--theme', 'dark');
const out = path.resolve(repo, arg('--out', 'docs/audit/evidence/1to1/2026-12-04/ir/android-home-0tasks-390.json'));

const contract = JSON.parse(fs.readFileSync(contractPath, 'utf8'));

function readText(p) {
  if (!fs.existsSync(p)) throw new Error(`missing file: ${p}`);
  return fs.readFileSync(p, 'utf8');
}
function decode(s) {
  return String(s)
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/\\'/g, "'");
}
function parseStringResources(xml) {
  const map = {};
  for (const m of xml.matchAll(/<string\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g)) {
    map[m[1]] = decode(m[2].replace(/<[^>]+>/g, ''));
  }
  return map;
}
function parseValueResources(xml) {
  const map = {};
  for (const m of xml.matchAll(/<(dimen|color)\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/\1>/g)) {
    map[m[2]] = decode(m[3].trim());
  }
  return map;
}
function parseStyles(xml) {
  const styles = {};
  for (const m of xml.matchAll(/<style\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/style>/g)) {
    const items = {};
    for (const it of m[2].matchAll(/<item\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/item>/g)) {
      items[it[1]] = decode(it[2].trim());
    }
    styles[m[1]] = items;
  }
  return styles;
}

const strings = parseStringResources(readText(stringsPath));
const dimens = parseValueResources(readText(dimensPath));
const lightColors = parseValueResources(readText(colorsPath));
const darkColors = fs.existsSync(nightColorsPath) ? parseValueResources(readText(nightColorsPath)) : {};
const colors = theme === 'dark' ? { ...lightColors, ...darkColors } : lightColors;
const styles = parseStyles(readText(stylesPath));

function resolveDimen(raw) {
  if (!raw) return null;
  if (raw.startsWith('@dimen/')) {
    const v = dimens[raw.slice(7)];
    return v ? parseFloat(v) : null;
  }
  const m = String(raw).match(/^(-?\d+(?:\.\d+)?)dp$/);
  return m ? Number(m[1]) : null;
}
function resolveColor(raw) {
  if (!raw) return null;
  if (raw.startsWith('@color/')) return colors[raw.slice(7)] || raw;
  return raw;
}
function resolveString(raw) {
  if (!raw) return null;
  if (raw.startsWith('@string/')) return strings[raw.slice(8)] ?? raw;
  return decode(raw);
}
function resolveStyleValue(style, prop) {
  if (!style) return null;
  return styles[style]?.[prop] ?? null;
}
function valueOf(node, prop) {
  if (node.attrs[prop] !== undefined) return node.attrs[prop];
  const style = node.attrs.style ? node.attrs.style.replace(/^@style\//, '') : null;
  return resolveStyleValue(style, prop);
}

function parseXml(xml) {
  const clean = xml.replace(/<!--[\s\S]*?-->/g, '');
  const root = { name: 'root', attrs: {}, children: [], parent: null, order: -1, line: 0 };
  const stack = [root];
  const re = /<(\/?)([A-Za-z0-9_.:-]+)([^>]*?)(\/?)>/g;
  let m;
  let order = 0;
  while ((m = re.exec(clean))) {
    if (m[1] === '/') {
      if (stack.length > 1) stack.pop();
      continue;
    }
    const attrs = {};
    const aRe = /([A-Za-z0-9_:.-]+)\s*=\s*"([^"]*)"/g;
    let a;
    while ((a = aRe.exec(m[3]))) attrs[a[1]] = decode(a[2]);
    const node = {
      name: m[2],
      attrs,
      children: [],
      parent: stack[stack.length - 1],
      order: order++,
      line: clean.slice(0, m.index).split(/\r?\n/).length,
    };
    node.parent.children.push(node);
    if (!m[4]) stack.push(node);
  }
  return root;
}

function walk(node, fn) {
  fn(node);
  for (const c of node.children) walk(c, fn);
}
function idOf(node) {
  const raw = node.attrs['android:id'];
  return raw ? raw.replace(/^@\+?id\//, '') : null;
}
function descendants(node) {
  const out = [];
  walk(node, (n) => { if (n !== node) out.push(n); });
  return out;
}
function ancestors(node) {
  const out = [];
  let cur = node.parent;
  while (cur) { out.push(cur); cur = cur.parent; }
  return out;
}
function lca(nodes) {
  if (!nodes.length) return null;
  if (nodes.length === 1) return nodes[0];
  let chain = [nodes[0], ...ancestors(nodes[0])];
  for (const n of nodes.slice(1)) {
    const set = new Set([n, ...ancestors(n)]);
    chain = chain.filter((x) => set.has(x));
  }
  return chain[0] || null;
}
function hex(raw) {
  const v = String(raw || '').trim();
  if (/^#[0-9A-Fa-f]{6,8}$/.test(v)) return v.toLowerCase();
  return v || null;
}

const layoutXml = readText(layoutPath);
const tree = parseXml(layoutXml);
const allNodes = [];
walk(tree, (n) => { if (n !== tree) allNodes.push(n); });
const byId = new Map();
for (const n of allNodes) {
  const id = idOf(n);
  if (id && !byId.has(id)) byId.set(id, n);
}

function summarizeSection(def, nextStart) {
  const nodes = (def.androidIds || []).map((id) => byId.get(id)).filter(Boolean);
  const missingIds = (def.androidIds || []).filter((id) => !byId.has(id));
  const start = nodes.length ? Math.min(...nodes.map((n) => n.order)) : null;
  // Sections are sequential ranges, not LCAs: hero/kicker/desc are siblings,
  // and dynamic containers (recent/checks) have no static children.
  const sub = start === null ? [] : allNodes.filter((n) => n.order >= start && (nextStart === null || n.order < nextStart));
  const root = nodes.length ? nodes[0].parent || nodes[0] : null;
  const texts = new Set();
  const fontSizes = new Set();
  const colorSet = new Set();
  const touches = [];
  for (const n of sub) {
    const text = resolveString(valueOf(n, 'android:text'));
    if (text) texts.add(text);
    const ts = resolveDimen(valueOf(n, 'android:textSize'));
    if (ts !== null) fontSizes.add(ts);
    const tc = hex(resolveColor(valueOf(n, 'android:textColor')));
    if (tc) colorSet.add(tc);
    const bg = hex(resolveColor(valueOf(n, 'android:background')));
    if (bg && bg.startsWith('#')) colorSet.add(bg);
    const isButton = /(?:^|\.)(?:MaterialButton|Button|ImageButton)$/.test(n.name) ||
      String(n.attrs['android:clickable'] || '').toLowerCase() === 'true';
    if (isButton) {
      const h = resolveDimen(valueOf(n, 'android:layout_height'));
      const w = resolveDimen(valueOf(n, 'android:layout_width'));
      const minH = resolveDimen(valueOf(n, 'android:minHeight'));
      const effectiveH = h !== null ? h : minH;
      const weightedW = w === 0 && (
        n.attrs['android:layout_weight'] !== undefined ||
        n.attrs['android:layout_columnWeight'] !== undefined
      );
      const effectiveW = weightedW ? null : w;
      touches.push({
        id: idOf(n),
        class: n.name,
        text: resolveString(valueOf(n, 'android:text')),
        w: effectiveW,
        h: effectiveH,
        under48: (effectiveH !== null && effectiveH < 48) || (effectiveW !== null && effectiveW < 48)
      });
    }
  }
  return {
    id: def.id,
    role: def.component || def.id,
    present: nodes.length > 0,
    visible: null,
    bounds: null,
    nodeCount: sub.length,
    texts: [...texts],
    fontSizes: [...fontSizes].sort((a, b) => a - b),
    colors: [...colorSet],
    touchTargets: touches,
    declaredVisibility: root ? (root.attrs['android:visibility'] || 'visible') : null,
    runtimeStateUnknown: true,
    meta: {
      androidIds: def.androidIds || [],
      missingIds,
      rootId: root ? idOf(root) : null,
      rootType: root ? root.name : null,
      note: 'static XML snapshot; runtime visibility/state must be verified by screenshot or instrumentation'
    }
  };
}

const defs = contract.order || [];
function firstOrder(def) {
  const nodes = (def.androidIds || []).map((id) => byId.get(id)).filter(Boolean);
  return nodes.length ? Math.min(...nodes.map((n) => n.order)) : null;
}
const sectionStarts = defs.map(firstOrder);
const errorOrder = byId.get('workbench_error_card') ? byId.get('workbench_error_card').order : null;
const sections = defs.map((def, i) => {
  let nextStart = null;
  for (let j = i + 1; j < sectionStarts.length; j += 1) {
    if (sectionStarts[j] !== null) { nextStart = sectionStarts[j]; break; }
  }
  // error_card sits after checks but belongs to the error state, not checks.
  if (def.id === 'checks' && errorOrder !== null) {
    nextStart = nextStart === null ? errorOrder : Math.min(nextStart, errorOrder);
  }
  return summarizeSection(def, nextStart);
});
const ir = {
  schema: 'autotask.ui-ir/v1',
  platform: 'android',
  route: contract.route || 'home',
  screenState,
  dataFixture,
  theme,
  viewport: { w: 390, h: 844, unit: 'dp' },
  fontScale: 1,
  source: path.relative(repo, layoutPath).replace(/\\/g, '/'),
  generatedAt: new Date().toISOString(),
  sections
};
fs.mkdirSync(path.dirname(out), { recursive: true });
fs.writeFileSync(out, JSON.stringify(ir, null, 2) + '\n', 'utf8');
console.log(`wrote ${path.relative(repo, out)}  sections=${sections.length}`);
for (const s of sections) {
  console.log(`${s.present ? 'present' : 'missing'} ${s.id.padEnd(12)} nodes=${String(s.nodeCount).padStart(3)} fonts=${s.fontSizes.join(',') || '-'} touch=${s.touchTargets.filter((t) => t.under48).length}/${s.touchTargets.length}`);
}
