#!/usr/bin/env node
/*
 * diff-ir.js - compare two AutoTask UI IR v1 snapshots.
 *
 * This is structural/token diff, not a pixel score. If screenState or
 * dataFixture differ, it refuses to call the pair comparable and says why.
 */
const fs = require('fs');
const path = require('path');

function arg(name, fallback) {
  const i = process.argv.indexOf(name);
  if (i >= 0 && process.argv[i + 1]) return process.argv[i + 1];
  return fallback;
}
const repo = path.resolve(__dirname, '..', '..');
const htmlPath = path.resolve(repo, arg('--html'));
const androidPath = path.resolve(repo, arg('--android'));
const outPath = path.resolve(repo, arg('--out', 'docs/audit/evidence/1to1/2026-12-04/ir/diff-home-390.json'));

if (!fs.existsSync(htmlPath) || !fs.existsSync(androidPath)) {
  console.error('both --html and --android IR files are required');
  process.exit(2);
}
const html = JSON.parse(fs.readFileSync(htmlPath, 'utf8'));
const android = JSON.parse(fs.readFileSync(androidPath, 'utf8'));
const yOriginId = arg('--y-origin', 'brand');
const htmlById = new Map((html.sections || []).map((s) => [s.id, s]));
const androidById = new Map((android.sections || []).map((s) => [s.id, s]));
const htmlOrigin = htmlById.get(yOriginId);
const androidOrigin = androidById.get(yOriginId);
const htmlOriginY = htmlOrigin && htmlOrigin.bounds ? htmlOrigin.bounds.y : 0;
const androidOriginY = androidOrigin && androidOrigin.bounds ? androidOrigin.bounds.y : 0;
const normalizeY = (bounds, originY) => bounds ? { ...bounds, y: bounds.y - originY } : null;

const norm = (s) => String(s || '')
  .replace(/\b\d{4}\.\d{2}\.\d{2}\b/g, '<date>')
  .replace(/\s+/g, ' ')
  .trim()
  .toLowerCase();
const textSet = (arr) => new Set((arr || []).map(norm).filter(Boolean));
const diffSet = (a, b) => [...a].filter((x) => !b.has(x));

const comparable = html.screenState === android.screenState && html.dataFixture === android.dataFixture;
const reasons = [];
if (html.screenState !== android.screenState) {
  reasons.push(`screenState: html=${html.screenState} android=${android.screenState}`);
}
if (html.dataFixture !== android.dataFixture) {
  reasons.push(`dataFixture: html=${html.dataFixture} android=${android.dataFixture}`);
}

const ids = [...new Set([...(html.sections || []).map((s) => s.id), ...(android.sections || []).map((s) => s.id)])];
const sectionDiffs = [];

for (const id of ids) {
  const h = htmlById.get(id) || { id, present: false, visible: false, texts: [], fontSizes: [], touchTargets: [], nodeCount: 0, bounds: null };
  const a = androidById.get(id) || { id, present: false, visible: null, texts: [], fontSizes: [], touchTargets: [], nodeCount: 0, bounds: null };
  const hText = textSet(h.texts);
  const aText = textSet(a.texts);
  const onlyHtmlText = diffSet(hText, aText);
  const onlyAndroidText = diffSet(aText, hText);
  const fontsUnknown = h.fontSizesUnknown === true || a.fontSizesUnknown === true;
  const hFonts = new Set(h.fontSizes || []);
  const aFonts = new Set(a.fontSizes || []);
  const onlyHtmlFonts = fontsUnknown ? [] : [...hFonts].filter((x) => !aFonts.has(x));
  const onlyAndroidFonts = fontsUnknown ? [] : [...aFonts].filter((x) => !hFonts.has(x));
  // Clipped targets (cut by the viewport or a scroll container) are reported
  // separately; only honestly-measured targets count as 48dp failures.
  const hTouchFail = (h.touchTargets || []).filter((t) => t.under48 && !t.clipped);
  const aTouchFail = (a.touchTargets || []).filter((t) => t.under48 && !t.clipped);
  const hTouchClipped = (h.touchTargets || []).filter((t) => t.clipped);
  const aTouchClipped = (a.touchTargets || []).filter((t) => t.clipped);

  const hBounds = normalizeY(h.bounds || null, htmlOriginY);
  const aBounds = normalizeY(a.bounds || null, androidOriginY);
  const boundsComparable = !!(h.visible && a.visible && hBounds && aBounds);
  const boundsDelta = boundsComparable
    ? {
        x: aBounds.x - hBounds.x,
        y: aBounds.y - hBounds.y,
        w: aBounds.w - hBounds.w,
        h: aBounds.h - hBounds.h,
      }
    : null;
  // If a section is a scroll region cut by the viewport bottom, its height is
  // chrome-dependent on each platform. Compare x/w/y but not h; flag it separately.
  const heightChromeDependent = !!(h.clippedBottom || a.clippedBottom);
  const boundsMismatch = !!(boundsDelta && [boundsDelta.x, boundsDelta.y, boundsDelta.w]
    .concat(heightChromeDependent ? [] : [boundsDelta.h])
    .some((v) => Math.abs(v) > 4));

  sectionDiffs.push({
    id,
    present: { html: h.present, android: a.present },
    visible: { html: h.visible, android: a.visible },
    nodeCount: { html: h.nodeCount, android: a.nodeCount },
    bounds: {
      html: hBounds,
      android: aBounds,
      rawHtml: h.bounds || null,
      rawAndroid: a.bounds || null,
      delta: boundsDelta,
      comparable: boundsComparable,
      mismatch: boundsMismatch,
      heightChromeDependent,
      threshold: 4,
      unit: 'dp/px',
      coordinateSpace: `content-relative-y:${yOriginId}`,
    },
    text: {
      shared: [...hText].filter((x) => aText.has(x)).length,
      onlyHtml: onlyHtmlText.slice(0, 12),
      onlyAndroid: onlyAndroidText.slice(0, 12),
      onlyHtmlCount: onlyHtmlText.length,
      onlyAndroidCount: onlyAndroidText.length,
    },
    fontSizes: {
      html: h.fontSizes || [],
      android: a.fontSizes || [],
      onlyHtml: onlyHtmlFonts,
      onlyAndroid: onlyAndroidFonts,
      unknown: fontsUnknown,
      note: fontsUnknown
        ? 'at least one side has no runtime font metrics; not a font mismatch, but not proof either'
        : 'html uses css px; android uses sp/dp. At 160dpi 1px≈1dp, but this is not a pixel proof.',
    },
    touch: {
      htmlUnder48: hTouchFail,
      androidUnder48: aTouchFail,
      htmlCount: hTouchFail.length,
      androidCount: aTouchFail.length,
      htmlClipped: hTouchClipped.length,
      androidClipped: aTouchClipped.length,
    },
    runtimeStateUnknown: a.runtimeStateUnknown === true,
  });
}

const touchFailures = sectionDiffs.reduce(
  (acc, s) => ({ html: acc.html + s.touch.htmlCount, android: acc.android + s.touch.androidCount }),
  { html: 0, android: 0 }
);
const missingSections = sectionDiffs
  .filter((s) => Boolean(s.visible.html) !== Boolean(s.visible.android))
  .map((s) => s.id);
const textMismatch = sectionDiffs.filter((s) => s.text.onlyHtmlCount || s.text.onlyAndroidCount).length;
const fontMismatch = sectionDiffs.filter((s) => !s.fontSizes.unknown && (s.fontSizes.onlyHtml.length || s.fontSizes.onlyAndroid.length)).length;
const geometryMismatch = sectionDiffs.filter((s) => s.bounds.mismatch).map((s) => s.id);
const geometryUnavailable = sectionDiffs.filter((s) => !s.bounds.comparable).map((s) => s.id);

const report = {
  schema: 'autotask.ui-ir-diff/v1',
  generatedAt: new Date().toISOString(),
  html: path.relative(repo, htmlPath).replace(/\\/g, '/'),
  android: path.relative(repo, androidPath).replace(/\\/g, '/'),
  comparable,
  comparability: {
    comparable,
    reasons,
    note: comparable
      ? 'same screenState and dataFixture; structural diff is meaningful, pixel diff still needs screenshots'
      : 'screenState/dataFixture differ; do not report this as a 1:1 score',
  },
  coordinateSpace: {
    yOriginSection: yOriginId,
    htmlOriginY,
    androidOriginY,
    x: 'absolute page x; expected to match once page inset is shared',
    y: 'section y minus the origin section y; removes OS status bar/livebar offset, preserves inter-section spacing',
  },
  summary: {
    sections: sectionDiffs.length,
    missingSections,
    textMismatchSections: textMismatch,
    fontMismatchSections: fontMismatch,
    geometryMismatchSections: geometryMismatch,
    geometryUnavailableSections: geometryUnavailable,
    touchFailures,
    androidRuntimeStateUnknown: sectionDiffs.filter((s) => s.runtimeStateUnknown).length,
  },
  sections: sectionDiffs,
};
fs.mkdirSync(path.dirname(outPath), { recursive: true });
fs.writeFileSync(outPath, JSON.stringify(report, null, 2) + '\n', 'utf8');

console.log(`comparable=${comparable}${comparable ? '' : '  ' + reasons.join('; ')}`);
console.log(`coordinateSpace=y-origin:${yOriginId} (html ${htmlOriginY}, android ${androidOriginY})`);
console.log(`geometry: mismatch=${geometryMismatch.length} unavailable=${geometryUnavailable.length}`);
console.log('section      present  visible(html/android)  texts(onlyHtml/onlyAndroid)  fonts(onlyHtml/onlyAndroid)  touchFail(h/a)');
for (const s of sectionDiffs) {
  console.log(
    `${s.id.padEnd(12)} ${String(s.present.html && s.present.android).padEnd(7)} ` +
    `${String(s.visible.html).padEnd(5)}/${String(s.visible.android).padEnd(5)} ` +
    `${String(s.text.onlyHtmlCount).padStart(3)}/${String(s.text.onlyAndroidCount).padStart(3)} ` +
    `${String(s.fontSizes.onlyHtml.length).padStart(3)}/${String(s.fontSizes.onlyAndroid.length).padStart(3)} ` +
    `${String(s.touch.htmlCount).padStart(3)}/${String(s.touch.androidCount).padStart(3)}`
  );
}
console.log(`wrote ${path.relative(repo, outPath)}`);
