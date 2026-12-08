#!/usr/bin/env node
/*
 * extract-android-runtime.js - turn a UIAutomator XML dump into AutoTask UI IR v1.
 *
 * Unlike extract-android.js (static XML), this adapter records what the running
 * app actually laid out: present/visible, bounds, clickable targets and text.
 * It does not know font sizes or colors; those stay explicitly unknown.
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
const dumpPath = path.resolve(repo, arg('--dump'));
const out = path.resolve(repo, arg('--out', 'docs/audit/evidence/1to1/2026-12-04/ir/android-home-runtime.json'));
const screenState = arg('--state', 'normal');
const dataFixture = arg('--fixture', '0-tasks');
const theme = arg('--theme', 'dark');

if (!dumpPath || !fs.existsSync(dumpPath)) {
  console.error('--dump with an existing UIAutomator XML file is required');
  process.exit(2);
}
const contract = JSON.parse(fs.readFileSync(contractPath, 'utf8'));
const xml = fs.readFileSync(dumpPath, 'utf8');

function decodeXml(s) {
  return String(s || '')
    .replace(/&#10;/g, '\n')
    .replace(/&#13;/g, '\r')
    .replace(/&#9;/g, '\t')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&amp;/g, '&');
}
function attrs(raw) {
  const o = {};
  const re = /([\w:-]+)="([^"]*)"/g;
  let m;
  while ((m = re.exec(raw))) o[m[1]] = decodeXml(m[2]);
  return o;
}
function parseBounds(s) {
  const m = String(s || '').match(/\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]/);
  if (!m) return null;
  const x1 = Number(m[1]), y1 = Number(m[2]), x2 = Number(m[3]), y2 = Number(m[4]);
  return { x: x1, y: y1, w: Math.max(0, x2 - x1), h: Math.max(0, y2 - y1) };
}
function shortId(id) {
  if (!id) return null;
  const i = id.indexOf(':id/');
  return i >= 0 ? id.slice(i + 4) : id;
}
function union(rects) {
  if (!rects.length) return null;
  const x1 = Math.min(...rects.map((r) => r.x));
  const y1 = Math.min(...rects.map((r) => r.y));
  const x2 = Math.max(...rects.map((r) => r.x + r.w));
  const y2 = Math.max(...rects.map((r) => r.y + r.h));
  return { x: x1, y: y1, w: x2 - x1, h: y2 - y1 };
}

// UIAutomator dumps a simple <node ...> / </node> tree. Build it with a stack.
const nodes = [];
const stack = [];
const tokenRe = /<node\b([^>]*?)(\/?)>|<\/node>/g;
let tm;
while ((tm = tokenRe.exec(xml))) {
  if (tm[0] === '</node>') {
    stack.pop();
    continue;
  }
  const a = attrs(tm[1]);
  const node = {
    index: nodes.length,
    parent: stack.length ? stack[stack.length - 1] : null,
    children: [],
    text: a.text || '',
    resourceId: a['resource-id'] || '',
    id: shortId(a['resource-id'] || ''),
    cls: a.class || '',
    package: a.package || '',
    contentDesc: a['content-desc'] || '',
    clickable: a.clickable === 'true',
    enabled: a.enabled !== 'false',
    selected: a.selected === 'true',
    bounds: parseBounds(a.bounds),
    drawingOrder: Number(a['drawing-order'] || 0),
  };
  if (node.parent != null) nodes[node.parent].children.push(node.index);
  nodes.push(node);
  if (!tm[2]) stack.push(node.index);
}

const root = nodes.find((n) => n.package === 'top.xjunz.tasker') || nodes[0];
const windowBounds = root ? root.bounds : null;

function descendants(i) {
  const out = [];
  const walk = (x) => {
    out.push(x);
    for (const c of nodes[x].children) walk(c);
  };
  walk(i);
  return out;
}
function ancestorChain(i) {
  const chain = [];
  let cur = i;
  while (cur != null) {
    chain.push(cur);
    cur = nodes[cur].parent;
  }
  return chain.reverse(); // root first
}
function lowestCommonAncestor(indices) {
  if (!indices.length) return null;
  const chains = indices.map(ancestorChain);
  let lca = null;
  const min = Math.min(...chains.map((c) => c.length));
  for (let k = 0; k < min; k++) {
    const v = chains[0][k];
    if (chains.every((c) => c[k] === v)) lca = v;
    else break;
  }
  return lca;
}
function visibleNode(n) {
  return !!(n && n.bounds && n.bounds.w > 0 && n.bounds.h > 0);
}
const windowClip = root && root.bounds ? root.bounds : null;
// A clickable/touch node is "clipped" when a scrollable ancestor intersects it,
// i.e. part of the declared bounds is out of view. Those cannot be sized honestly.
function scrollableAncestorBounds(i) {
  let cur = nodes[i].parent;
  while (cur != null) {
    if (nodes[cur].bounds && /ScrollView|RecyclerView|HorizontalScrollView|NestedScrollView/.test(nodes[cur].cls)) {
      return nodes[cur].bounds;
    }
    cur = nodes[cur].parent;
  }
  return windowClip;
}
// Truncation detection, not edge-touching: a full-width card legitimately touches
// both left and right container edges, so touching an edge proves nothing. A node
// is treated as viewport-truncated only when it is materially shorter/narrower
// than its same-id siblings inside the same section (UIAutomator cuts the last
// partially-scrolled row). Returns the clipped flag plus the sibling baseline.
function clippedByContainer(n, i, baseline) {
  if (!n.bounds) return false;
  if (!baseline) return false;
  const tol = 0.8;
  return n.bounds.h < baseline.h * tol || n.bounds.w < baseline.w * tol;
}
function siblingBaseline(visible, id) {
  const same = visible.filter((x) => x.id === id);
  if (same.length < 2) return null;
  const med = (vals) => {
    const v = [...vals].sort((a, b) => a - b);
    const m = Math.floor(v.length / 2);
    return v.length % 2 ? v[m] : (v[m - 1] + v[m]) / 2;
  };
  return { h: med(same.map((x) => x.bounds.h)), w: med(same.map((x) => x.bounds.w)) };
}
function sectionContainerBottom(indices) {
  let bottom = windowClip ? windowClip.y + windowClip.h : null;
  for (const i of indices) {
    const box = scrollableAncestorBounds(i);
    if (box) bottom = bottom == null ? box.y + box.h : Math.min(bottom, box.y + box.h);
  }
  return bottom;
}
function collectSection(def) {
  const ids = new Set(def.androidIds || []);
  const matched = nodes.filter((n) => n.id && ids.has(n.id));
  if (!matched.length) {
    return {
      id: def.id,
      role: def.component || def.id,
      present: false,
      visible: false,
      bounds: null,
      nodeCount: 0,
      texts: [],
      fontSizes: [],
      colors: [],
      touchTargets: [],
      fontSizesUnknown: true,
      colorsUnknown: true,
      declaredVisibility: 'absent',
      runtimeStateUnknown: false,
      meta: { androidIds: [...ids], matchedIds: [] },
    };
  }
  const roots = matched.length === 1
    ? descendants(matched[0].index)
    : matched.flatMap((n) => descendants(n.index));
  const all = roots.map((i) => nodes[i]);
  const visible = all.filter(visibleNode);
  const texts = [...new Set(visible.map((n) => n.text).filter(Boolean))];
  const touchNodes = visible.filter((n) => n.clickable || /Button|ImageButton/.test(n.cls));
  const clippedCount = touchNodes.filter((n) => {
    const b = siblingBaseline(visible, n.id);
    return clippedByContainer(n, n.index, b);
  }).length;
  const touchTargets = touchNodes
    .map((n) => {
      const clipped = clippedByContainer(n, n.index, siblingBaseline(visible, n.id));
      return {
        id: n.id || null,
        class: n.cls || null,
        text: n.text || null,
        contentDesc: n.contentDesc || null,
        w: n.bounds.w,
        h: n.bounds.h,
        clipped,
        under48: !clipped && (n.bounds.w < 48 || n.bounds.h < 48),
      };
    });
  const secBounds = union(visible.map((n) => n.bounds));
  const containerBottom = sectionContainerBottom(matched.map((n) => n.index));
  const clippedBottom = !!(secBounds && containerBottom != null && secBounds.y + secBounds.h >= containerBottom - 1);
  return {
    id: def.id,
    role: def.component || def.id,
    present: true,
    visible: visible.length > 0,
    bounds: secBounds,
    clippedBottom,
    nodeCount: visible.length,
    texts,
    fontSizes: [],
    colors: [],
    touchTargets,
    fontSizesUnknown: true,
    colorsUnknown: true,
    declaredVisibility: null,
    runtimeStateUnknown: false,
    meta: {
      androidIds: [...ids],
      matchedIds: [...new Set(matched.map((n) => n.id))],
      rootIds: [...new Set(matched.map((n) => n.id))],
      contentDescs: [...new Set(visible.map((n) => n.contentDesc).filter(Boolean))],
      clippedNodes: clippedCount,
    },
  };
}

const sections = (contract.order || []).map(collectSection);
const ir = {
  schema: 'autotask.ui-ir/v1',
  platform: 'android-runtime',
  route: contract.route,
  screenState,
  dataFixture,
  theme,
  viewport: windowBounds ? { w: windowBounds.w, h: windowBounds.h, unit: 'dp' } : null,
  fontScale: null,
  source: path.relative(repo, dumpPath).replace(/\\/g, '/'),
  generatedAt: new Date().toISOString(),
  runtime: {
    uiDump: true,
    fontMetrics: false,
    colorMetrics: false,
    note: 'UIAutomator exposes text, bounds and clickability; it does not expose computed text size or color.',
  },
  sections,
};

fs.mkdirSync(path.dirname(out), { recursive: true });
fs.writeFileSync(out, JSON.stringify(ir, null, 2) + '\n', 'utf8');
console.log(`wrote ${path.relative(repo, out)}  sections=${sections.length}  viewport=${ir.viewport ? ir.viewport.w + 'x' + ir.viewport.h : '-'}`);
for (const s of sections) {
  console.log(`${s.visible ? 'VISIBLE' : 'absent '} ${s.id.padEnd(12)} nodes=${String(s.nodeCount).padStart(3)} texts=${s.texts.length} bounds=${s.bounds ? `${s.bounds.x},${s.bounds.y},${s.bounds.w}x${s.bounds.h}` : '-'}`);
}
