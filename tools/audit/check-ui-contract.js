#!/usr/bin/env node
/*
 * check-ui-contract.js - AutoTask UI Contract v1 checker.
 *
 * This is deliberately narrow: it validates one page contract against the
 * Android Views resources that implement it. It does not pretend to prove
 * visual 1:1; screenshot/structural verification is a separate layer.
 *
 * Usage:
 *   node tools/audit/check-ui-contract.js --contract design/final/contract/home.contract.json
 *   node tools/audit/check-ui-contract.js --contract ... --out docs/audit/evidence/1to1/2026-12-04/home-contract.json
 */
const fs = require('fs');
const path = require('path');

const repo = path.resolve(__dirname, '..', '..');

function arg(name, fallback) {
  const i = process.argv.indexOf(name);
  if (i >= 0 && process.argv[i + 1]) return process.argv[i + 1];
  return fallback;
}

const contractPath = path.resolve(repo, arg('--contract', 'design/final/contract/home.contract.json'));
const outPath = path.resolve(
  repo,
  arg('--out', 'docs/audit/evidence/1to1/2026-12-04/home-contract.json')
);

const checks = [];
function add(level, code, message, extra) {
  checks.push({ level, code, message, ...(extra || {}) });
}
function pass(code, message, extra) { add('PASS', code, message, extra); }
function warn(code, message, extra) { add('WARN', code, message, extra); }
function fail(code, message, extra) { add('FAIL', code, message, extra); }

function readText(p) {
  if (!fs.existsSync(p)) return null;
  return fs.readFileSync(p, 'utf8');
}

function lineOf(text, index) {
  return text.slice(0, index).split(/\r?\n/).length;
}

function parseTags(xml) {
  const clean = xml.replace(/<!--[\s\S]*?-->/g, '');
  const tags = [];
  const re = /<([A-Za-z0-9_.-]+)([^>]*)>/g;
  let m;
  while ((m = re.exec(clean))) {
    const attrs = {};
    const aRe = /([A-Za-z0-9_:.-]+)\s*=\s*"([^"]*)"/g;
    let a;
    while ((a = aRe.exec(m[2]))) attrs[a[1]] = a[2];
    tags.push({ name: m[1], attrs, index: m.index, line: lineOf(clean, m.index) });
  }
  return tags;
}

function idOf(tag) {
  const raw = tag.attrs['android:id'];
  if (!raw) return null;
  return raw.replace(/^@\+?id\//, '');
}

function dpValue(raw) {
  if (!raw) return null;
  const m = String(raw).match(/^(\d+(?:\.\d+)?)dp$/);
  return m ? Number(m[1]) : null;
}

function parseStringResources(xml) {
  const out = {};
  if (!xml) return out;
  const re = /<string\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g;
  let m;
  while ((m = re.exec(xml))) {
    out[m[1]] = m[2]
      .replace(/&amp;/g, '&')
      .replace(/&lt;/g, '<')
      .replace(/&gt;/g, '>')
      .replace(/&quot;/g, '"')
      .replace(/\\'/g, "'");
  }
  return out;
}

const contractText = readText(contractPath);
if (!contractText) {
  console.error(`contract not found: ${contractPath}`);
  process.exit(2);
}

let contract;
try {
  contract = JSON.parse(contractText);
} catch (e) {
  console.error(`contract JSON parse failed: ${e.message}`);
  process.exit(2);
}

if (contract.schema !== 'autotask.ui-contract/v1') {
  fail('contract_schema', `expected autotask.ui-contract/v1, got ${contract.schema || '(missing)'}`);
} else {
  pass('contract_schema', 'schema is autotask.ui-contract/v1');
}
if (contract.route !== 'home' && contract.route !== 'tasks') {
  warn('contract_route', `this checker targets home/tasks; got ${contract.route}`);
} else {
  pass('contract_route', `route is ${contract.route}`);
}
if (!contract.stateModel || !Array.isArray(contract.stateModel.screenState) || !Array.isArray(contract.stateModel.dataFixture)) {
  fail('contract_state_model', 'contract must declare stateModel.screenState and stateModel.dataFixture');
} else {
  pass('contract_state_model', 'state and data fixture are modeled separately');
}

// 1a. Code-assembled pages declare androidSource; ids live in ids.xml and are
// assigned in Kotlin, so the "layout" for order/presence purposes is that set.
const androidSourceRel = contract.source && contract.source.androidSource
  ? contract.source.androidSource
  : null;
const androidSourcePath = androidSourceRel ? path.resolve(repo, androidSourceRel) : null;
const androidSource = androidSourcePath ? readText(androidSourcePath) : null;
if (androidSourceRel) {
  if (!androidSource) {
    fail('android_source_present', `androidSource not found: ${androidSourceRel}`);
  } else {
    pass('android_source_present', `androidSource found: ${androidSourceRel}`);
  }
  const idsXml = readText(path.resolve(repo, 'app/src/main/res/values/ids.xml')) || '';
  const declared = new Set();
  for (const m of idsXml.matchAll(/<item\s+name="([^"]+)"\s+type="id"/g)) declared.add(m[1]);
  // Row-level ids live in their own XML layout; collect any layout id the contract names.
  const layoutIdSet = new Set();
  for (const section of contract.order || []) {
    for (const id of section.androidIds || []) {
      if (/^task_/.test(id)) layoutIdSet.add(id);
    }
  }
  const rowLayout = readText(path.resolve(repo, 'app/src/main/res/layout/item_task_row.xml')) || '';
  const rowDeclared = new Set();
  for (const m of rowLayout.matchAll(/android:id="@\+id\/([A-Za-z0-9_]+)"/g)) rowDeclared.add(m[1]);
  const missingIds = [];
  const missingInKotlin = [];
  for (const section of contract.order || []) {
    for (const id of section.androidIds || []) {
      const inRowLayout = rowDeclared.has(id);
      if (!declared.has(id) && !inRowLayout) missingIds.push(`${section.id}:${id}`);
      else if (inRowLayout) continue;
      else if (!new RegExp(`R\\.id\\.${id}\\b`).test(androidSource)) missingInKotlin.push(`${section.id}:${id}`);
    }
  }
  if (missingIds.length) {
    fail('section_id_missing', `${missingIds.length} contract id(s) not declared in ids.xml`, { samples: missingIds.slice(0, 12) });
  } else if (missingInKotlin.length) {
    fail('section_id_unassigned', `${missingInKotlin.length} id(s) declared but not assigned in Kotlin`, { samples: missingInKotlin.slice(0, 12) });
  } else {
    pass('section_ids_present', 'all code-assembled section ids exist and are assigned');
  }
}

const layoutRel = contract.source && contract.source.androidLayout
  ? contract.source.androidLayout
  : 'app/src/main/res/layout/fragment_workbench.xml';
const layoutPath = path.resolve(repo, layoutRel);
const layout = readText(layoutPath);
if (!layout) {
  fail('layout_present', `layout not found: ${layoutRel}`);
} else {
  pass('layout_present', `layout found: ${layoutRel}`);
}

const tags = layout ? parseTags(layout) : [];
const idIndex = new Map();
for (const t of tags) {
  const id = idOf(t);
  if (id && !idIndex.has(id)) idIndex.set(id, t);
}

// 1. Section presence and document order (XML layout only; code-assembled pages
// are verified by id presence above, not by Kotlin source order).
if (!androidSource) {
  let lastIndex = -1;
  let orderOk = true;
  for (const section of contract.order || []) {
    let sectionIndex = null;
    for (const id of section.androidIds || []) {
      const tag = idIndex.get(id);
      if (!tag) {
        fail('section_id_missing', `${section.id}: missing @id/${id}`, { section: section.id, id });
        orderOk = false;
        continue;
      }
      if (sectionIndex === null || tag.index < sectionIndex) sectionIndex = tag.index;
    }
    if (sectionIndex === null) continue;
    if (sectionIndex < lastIndex) {
      fail('section_order', `${section.id} appears before the previous section`, { section: section.id });
      orderOk = false;
    }
    lastIndex = sectionIndex;
  }
  if (orderOk) pass('section_order', 'all contract sections exist in declared order');
} else {
  warn('section_order_manual', 'code-assembled page: section order verified by runtime UI IR, not static source order');
}

// 2. No hardcoded hex colors in layout.
if (layout) {
  const hex = [...layout.matchAll(/#[0-9A-Fa-f]{6,8}\b/g)];
  if (hex.length) {
    fail('hardcoded_hex', `${hex.length} hardcoded color(s) in layout`, {
      samples: hex.slice(0, 5).map((m) => ({ value: m[0], line: lineOf(layout, m.index) })),
    });
  } else {
    pass('hardcoded_hex', 'no hardcoded hex colors in layout');
  }
}

// 3. No literal textSize; all sizes must come from @dimen or styles.
if (layout) {
  const literal = [...layout.matchAll(/android:textSize\s*=\s*"(\d+(?:\.\d+)?)sp"/g)];
  if (literal.length) {
    fail('literal_text_size', `${literal.length} literal textSize value(s) in layout`, {
      samples: literal.slice(0, 8).map((m) => ({ value: m[1] + 'sp', line: lineOf(layout, m.index) })),
    });
  } else {
    pass('literal_text_size', 'no literal sp textSize in layout');
  }
}

// 4. Clickable targets: literal heights below 48dp are a fail.
if (layout) {
  const undersized = [];
  for (const t of tags) {
    const clickable = String(t.attrs['android:clickable'] || '').toLowerCase() === 'true' ||
      t.name === 'Button' ||
      t.name === 'ImageButton' ||
      /MaterialButton$/.test(t.name);
    if (!clickable) continue;
    const h = dpValue(t.attrs['android:layout_height']);
    const w = dpValue(t.attrs['android:layout_width']);
    const id = idOf(t) || t.name;
    // 0dp is a valid fill/weight value, not a measured 0dp target.
    const weightedWidth = w === 0 && (
      t.attrs['android:layout_weight'] !== undefined ||
      t.attrs['android:layout_columnWeight'] !== undefined
    );
    const weightedHeight = h === 0 && t.attrs['android:layout_weight'] !== undefined;
    if (h !== null && !weightedHeight && h < contract.constraints.minTouchDp) {
      undersized.push({ id, dimension: 'height', value: h, line: t.line });
    }
    if (w !== null && !weightedWidth && w < contract.constraints.minTouchDp) {
      undersized.push({ id, dimension: 'width', value: w, line: t.line });
    }
  }
  if (undersized.length) {
    fail('touch_target', `${undersized.length} clickable target(s) below ${contract.constraints.minTouchDp}dp`, {
      samples: undersized.slice(0, 12),
    });
  } else {
    pass('touch_target', `all literal clickable targets are >= ${contract.constraints.minTouchDp}dp`);
  }
}

// 5. ImageButton must have contentDescription.
if (layout) {
  const missingCd = [];
  for (const t of tags) {
    if (t.name !== 'ImageButton') continue;
    if (!t.attrs['android:contentDescription']) {
      missingCd.push({ id: idOf(t) || '(no id)', line: t.line });
    }
  }
  if (missingCd.length) {
    fail('imagebutton_content_description', `${missingCd.length} ImageButton(s) without contentDescription`, {
      samples: missingCd,
    });
  } else {
    pass('imagebutton_content_description', 'all ImageButtons have contentDescription');
  }
}

// 6. Referenced drawables exist.
if (layout) {
  const refs = new Set();
  for (const t of tags) {
    for (const key of ['android:src', 'android:background']) {
      const raw = t.attrs[key];
      if (!raw) continue;
      const m = String(raw).match(/^@drawable\/([A-Za-z0-9_]+)$/);
      if (m) refs.add(m[1]);
    }
  }
  const missing = [];
  for (const name of refs) {
    const candidates = [
      path.join(repo, 'app/src/main/res/drawable', `${name}.xml`),
      path.join(repo, 'app/src/main/res/drawable', `${name}.png`),
    ];
    if (!candidates.some((p) => fs.existsSync(p))) missing.push(name);
  }
  if (missing.length) {
    fail('drawable_refs', `${missing.length} referenced drawable(s) not found`, { samples: missing.slice(0, 12) });
  } else {
    pass('drawable_refs', `${refs.size} referenced drawable(s) exist`);
  }
}

// 7. Semantic color tokens exist in both themes.
const colorRel = 'app/src/main/res/values/colors_autotask.xml';
const nightRel = 'app/src/main/res/values-night/colors_autotask.xml';
function colorNames(p) {
  const xml = readText(path.resolve(repo, p));
  const out = new Set();
  if (!xml) return out;
  for (const m of xml.matchAll(/<color\s+name="([^"]+)"/g)) out.add(m[1]);
  return out;
}
const lightColors = colorNames(colorRel);
const darkColors = colorNames(nightRel);
const expectedColors = (contract.tokens && contract.tokens.colors) || [];
const missingLight = expectedColors.filter((n) => !lightColors.has(n));
const missingDark = expectedColors.filter((n) => !darkColors.has(n));
if (missingLight.length || missingDark.length) {
  fail('semantic_colors', 'contract colors missing from light/dark resources', {
    missingLight,
    missingDark,
  });
} else {
  pass('semantic_colors', `${expectedColors.length} contract colors exist in both themes`);
}

// 8. Copy expectations: preferred text, or an explicitly allowed fallback.
const stringsXml = readText(path.resolve(repo, 'app/src/main/res/values/strings_autotask.xml'));
const strings = parseStringResources(stringsXml);
for (const [name, spec] of Object.entries(contract.copy || {})) {
  const actual = strings[name];
  const severity = spec.severity === 'warn' ? 'WARN' : 'FAIL';
  if (actual === undefined) {
    add(severity, 'copy_missing', `string resource ${name} is missing`, { name });
  } else if (actual === spec.preferred) {
    pass('copy_ok', `${name} = ${actual}`, { name });
  } else if (spec.fallback && actual === spec.fallback) {
    warn('copy_fallback', `${name} uses fallback "${actual}" instead of preferred "${spec.preferred}"`, {
      name,
      actual,
      preferred: spec.preferred,
    });
  } else {
    add(severity, 'copy_mismatch', `${name} = "${actual}", expected "${spec.preferred}"`, {
      name,
      actual,
      preferred: spec.preferred,
    });
  }
}

// 9. Icon map drawables exist.
const iconMap = readText(path.resolve(repo, 'design/final/icon-map.json'));
if (iconMap) {
  try {
    const map = JSON.parse(iconMap);
    const missing = [];
    for (const item of map.symbols || []) {
      if (!item.drawable) continue;
      const candidates = [
        path.join(repo, 'app/src/main/res/drawable', `${item.drawable}.xml`),
        path.join(repo, 'app/src/main/res/drawable', `${item.drawable}.png`),
      ];
      if (!candidates.some((p) => fs.existsSync(p))) missing.push(item.drawable);
    }
    if (missing.length) {
      fail('icon_map_drawables', `${missing.length} icon-map drawable(s) not found`, { samples: missing.slice(0, 12) });
    } else {
      pass('icon_map_drawables', `${(map.symbols || []).length} icon-map drawables exist`);
    }
  } catch (e) {
    fail('icon_map_parse', `icon-map.json parse failed: ${e.message}`);
  }
} else {
  warn('icon_map_missing', 'design/final/icon-map.json not found');
}

// 10. State behavior cannot be inferred from XML alone.
warn(
  'state_behavior_manual',
  'state behavior (empty keep/zero, loading skeleton, error/denied actions) requires runtime or screenshot verification; this checker does not claim it'
);

const summary = {
  pass: checks.filter((c) => c.level === 'PASS').length,
  warn: checks.filter((c) => c.level === 'WARN').length,
  fail: checks.filter((c) => c.level === 'FAIL').length,
};
const ok = summary.fail === 0;
const report = {
  schema: 'autotask.ui-contract-report/v1',
  generatedAt: new Date().toISOString(),
  contract: path.relative(repo, contractPath).replace(/\\/g, '/'),
  layout: path.relative(repo, layoutPath).replace(/\\/g, '/'),
  ok,
  summary,
  checks,
};

fs.mkdirSync(path.dirname(outPath), { recursive: true });
fs.writeFileSync(outPath, JSON.stringify(report, null, 2) + '\n', 'utf8');

for (const c of checks) {
  const line = c.line ? `:${c.line}` : '';
  console.log(`${c.level.padEnd(4)} ${c.code.padEnd(28)} ${c.message}${line}`);
}
console.log(`\nRESULT: ${ok ? 'PASS' : 'FAIL'}  pass=${summary.pass} warn=${summary.warn} fail=${summary.fail}`);
console.log(`report: ${path.relative(repo, outPath).replace(/\\/g, '/')}`);
process.exit(ok ? 0 : 1);
