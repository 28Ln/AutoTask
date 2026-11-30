#!/usr/bin/env node
/*
 * check-contrast.js - WCAG contrast audit for AutoTask platform tokens.
 * Parses res/values(-night)/colors_autotask.xml and computes contrast ratios for
 * the text/surface pairs defined in UI_SPEC 7.2. Exit non-zero if any required pair
 * falls below its threshold.
 *
 * Required: body/bodySmall >= 4.5:1 ; headings (h1..display) >= 3:1 ; text_3 (micro/decorative) informational only.
 */
const fs = require('fs');
const path = require('path');

const repo = path.resolve(__dirname, '..', '..');

function parseColors(rel) {
  const p = path.join(repo, rel);
  const out = {};
  if (!fs.existsSync(p)) return out;
  for (const line of fs.readFileSync(p, 'utf8').split(/\r?\n/)) {
    const m = line.match(/<color\s+name="([^"]+)"\s*>\s*#([0-9A-Fa-f]{6,8})\s*</);
    if (m) out[m[1]] = m[2];
  }
  return out;
}

// parse #RRGGBB or #AARRGGBB -> [r,g,b,a] with a in 0..1 (composite over white assumed for panel bg if provided)
function hexToRgb(hex) {
  let h = hex.trim();
  let a = 1;
  if (h.length === 8) { a = parseInt(h.slice(0, 2), 16) / 255; h = h.slice(2); }
  return { r: parseInt(h.slice(0, 2), 16), g: parseInt(h.slice(2, 4), 16), b: parseInt(h.slice(4, 6), 16), a };
}

function composite(fg, bg) { // fg may have alpha; bg opaque
  if (fg.a >= 1) return { r: fg.r, g: fg.g, b: fg.b };
  return {
    r: Math.round(fg.r * fg.a + bg.r * (1 - fg.a)),
    g: Math.round(fg.g * fg.a + bg.g * (1 - fg.a)),
    b: Math.round(fg.b * fg.a + bg.b * (1 - fg.a)),
  };
}

function relLum(c) {
  const f = (v) => { v /= 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); };
  return 0.2126 * f(c.r) + 0.7152 * f(c.g) + 0.0722 * f(c.b);
}

function contrast(fgHex, bgHex) {
  const bg = hexToRgb(bgHex);
  const bgOp = { r: bg.r, g: bg.g, b: bg.b };
  const fg = composite(hexToRgb(fgHex), bgOp);
  const l1 = relLum(fg) + 0.05;
  const l2 = relLum(bgOp) + 0.05;
  const hi = Math.max(l1, l2), lo = Math.min(l1, l2);
  return hi / lo;
}

// pairs: [fg, bg, threshold, note]
const PAIRS = [
  ['autotask_text',      'autotask_bg',      3.0, 'heading/display on bg'],
  ['autotask_text',      'autotask_surface', 3.0, 'heading on surface'],
  ['autotask_text_2',    'autotask_bg',      4.5, 'body/bodySmall on bg'],
  ['autotask_text_2',    'autotask_surface', 4.5, 'body/bodySmall on surface'],
  ['autotask_accent_on', 'autotask_accent',  4.5, 'on-accent text (buttons)'],
  ['autotask_text',      'autotask_surface_2', 3.0, 'heading on surface_2'],
  ['autotask_text_2',    'autotask_surface_2', 4.5, 'body on surface_2'],
];

const themes = [
  { name: 'light', colors: parseColors('app/src/main/res/values/colors_autotask.xml') },
  { name: 'dark',  colors: parseColors('app/src/main/res/values-night/colors_autotask.xml') },
];

let fails = 0, rows = 0;
const out = [];
out.push('theme,pair,fg_hex,bg_hex,ratio,threshold,result,note');
for (const t of themes) {
  for (const [fg, bg, thr, note] of PAIRS) {
    if (!t.colors[fg] || !t.colors[bg]) { out.push(`${t.name},${fg}/${bg},,,"","",MISSING,${note}`); fails++; continue; }
    const r = contrast(t.colors[fg], t.colors[bg]);
    const ok = r >= thr;
    if (!ok) fails++;
    rows++;
    out.push(`${t.name},${fg}/${bg},${t.colors[fg]},${t.colors[bg]},${r.toFixed(2)},${thr},${ok ? 'PASS' : 'FAIL'},${note}`);
    console.log(`${t.name.padEnd(5)} ${(fg + '/' + bg).padEnd(38)} ${r.toFixed(2)}  (need ${thr})  ${ok ? 'PASS' : 'FAIL'}  ${note}`);
  }
}

const outPath = path.join(repo, 'docs/audit/evidence/theme/contrast.csv');
fs.mkdirSync(path.dirname(outPath), { recursive: true });
fs.writeFileSync(outPath, out.join('\n') + '\n', 'utf8');
console.log(`\nrows=${rows} fails=${fails} -> ${path.relative(repo, outPath)}`);
process.exit(fails === 0 ? 0 : 1);