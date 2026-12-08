#!/usr/bin/env node
/**
 * Dashboard / CSV / progress consistency gate.
 *
 * 2026-12-09 起：旧 HTML 看板 docs/PROJECT_STATUS.html 已归档到
 *   docs/archive/board-20261208/PROJECT_STATUS.html（冻结快照，不再更新）。
 * 当前唯一 active 看板是 prototype/board/PROJECT-BASELINE.html（其门禁见
 *   prototype/board/tools/board_gate.py），当前指标源是 docs/board-data/*.json，
 *   校验见 tools/board/validate_data.py。
 *
 * 本脚本保留仍然有意义的部分：workflow/metrics.json ↔ CSV 快照 ↔ progress-state
 * 三者等值 + as_of 对齐；旧 HTML 已退休，存在时仍按旧逻辑比对（便于回溯/回滚）。
 */
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const htmlPathCurrent = path.join(root, 'docs/PROJECT_STATUS.html');
const htmlPathArchived = path.join(root, 'docs/archive/board-20261208/PROJECT_STATUS.html');
const csvPath = path.join(root, 'docs/exports/AutoTask-progress-2026-12-02.csv');
const progressPath = path.join(root, 'workflow/progress-state.json');
const metricsPath = path.join(root, 'workflow/metrics.json');
const failures = [];

const legacyRetired = !fs.existsSync(htmlPathCurrent);
const htmlPath = legacyRetired ? htmlPathArchived : htmlPathCurrent;

for (const [label, file] of [
  [legacyRetired ? 'docs/archive/board-20261208/PROJECT_STATUS.html' : 'docs/PROJECT_STATUS.html', htmlPath],
  ['docs/exports/AutoTask-progress-2026-12-02.csv', csvPath],
  ['workflow/progress-state.json', progressPath],
  ['workflow/metrics.json', metricsPath],
]) {
  if (!fs.existsSync(file)) failures.push(`missing ${label}`);
}
if (legacyRetired) {
  // 退休必须留下可追溯的 redirect + 冻结快照，避免"看板凭空消失"
  const redirect = path.join(root, 'docs/board/README.md');
  if (!fs.existsSync(redirect)) failures.push('missing docs/board/README.md (archived-board redirect)');
  else if (!fs.readFileSync(redirect, 'utf8').includes('prototype/board/PROJECT-BASELINE.html')) {
    failures.push('docs/board/README.md must point to prototype/board/PROJECT-BASELINE.html');
  }
}
if (failures.length) {
  console.error(failures.join('\n'));
  process.exit(1);
}

const html = fs.readFileSync(htmlPath, 'utf8');
const csv = fs.readFileSync(csvPath, 'utf8').trim().split(/\r?\n/);
const metrics = JSON.parse(fs.readFileSync(metricsPath, 'utf8'));
const progress = JSON.parse(fs.readFileSync(progressPath, 'utf8'));

const rows = csv.slice(1).map(line => {
  const parts = line.split(',');
  return { metric: parts[0], label: parts[1], value: parts[2], unit: parts[3], source: parts[4] };
});
const csvMap = new Map(rows.map(r => [r.metric, r.value]));
const metricMap = new Map(
  Object.entries(metrics.metrics || {}).map(([key, item]) => [key, String(item.value)])
);

const requiredHtml = [
  'weighted_delivery',
  'page_1to1_avg',
  'page_1to1_pass',
  'jvm_tests',
  'route_coverage',
  'state_coverage',
  'full_chain',
  'real_e2e',
  'build_pass',
  'page_function_avg',
  'design_single_source',
  'repo_hygiene',
];
const requiredCsv = [
  ...requiredHtml,
  'jvm_failures',
  'lint_errors',
  'lint_warnings',
  'sheet_parity',
  'icon_mapping',
  'motion_keyframes',
  'skeleton_pages',
  'active_task_graphs',
  'production_state_evidence',
  'governance_checks',
];

for (const key of requiredCsv) {
  if (!metricMap.has(key)) failures.push(`metrics.json missing metric: ${key}`);
  if (!csvMap.has(key)) failures.push(`CSV missing metric: ${key}`);
  if (metricMap.has(key) && csvMap.has(key) && csvMap.get(key) !== metricMap.get(key)) {
    failures.push(`metric mismatch ${key}: csv=${csvMap.get(key)} metrics=${metricMap.get(key)}`);
  }
}

if (!legacyRetired) {
  const htmlMetrics = new Map();
  const re = /data-metric="([^"]+)"\s+data-value="([^"]+)"/g;
  let m;
  while ((m = re.exec(html))) {
    if (htmlMetrics.has(m[1]) && htmlMetrics.get(m[1]) !== m[2]) {
      failures.push(`duplicate metric with different values: ${m[1]}`);
    }
    htmlMetrics.set(m[1], m[2]);
  }
  for (const key of requiredHtml) {
    if (!htmlMetrics.has(key)) failures.push(`HTML missing metric: ${key}`);
    if (metricMap.has(key) && htmlMetrics.has(key) && htmlMetrics.get(key) !== metricMap.get(key)) {
      failures.push(`metric mismatch ${key}: html=${htmlMetrics.get(key)} metrics=${metricMap.get(key)}`);
    }
    if (csvMap.has(key) && htmlMetrics.has(key) && csvMap.get(key) !== htmlMetrics.get(key)) {
      failures.push(`metric mismatch ${key}: csv=${csvMap.get(key)} html=${htmlMetrics.get(key)}`);
    }
  }
  for (const [key, value] of htmlMetrics) {
    if (csvMap.has(key) && csvMap.get(key) !== value) {
      failures.push(`metric mismatch ${key}: csv=${csvMap.get(key)} html=${value}`);
    }
  }
  const htmlAsOf = /<meta\s+name="snapshot-as-of"\s+content="([^"]+)"/.exec(html);
  if (!htmlAsOf) failures.push('HTML missing <meta name="snapshot-as-of">');
  else if (htmlAsOf[1] !== metrics.as_of) failures.push(`HTML as_of=${htmlAsOf[1]} != metrics.as_of=${metrics.as_of}`);
  const pageRows = (html.match(/data-score="\d+"/g) || []).length;
  if (pageRows !== 14) failures.push(`expected 14 page rows, got ${pageRows}`);
  if (/(https?:)?\/\//.test(html.replace(/<!--[\s\S]*?-->/g, ''))) {
    failures.push('HTML must be self-contained: external URL found');
  }
  if (!html.includes('docs/00-canon/')) failures.push('HTML must name the canonical source');
}

const progressMetrics = (progress.dashboard && progress.dashboard.metrics) || {};
for (const key of requiredCsv) {
  if (progressMetrics[key] !== metricMap.get(key)) {
    failures.push(`metric drift ${key}: metrics=${metricMap.get(key)} progress=${progressMetrics[key]}`);
  }
}
if (progress.dashboard && progress.dashboard.metricsHead !== metrics.head) {
  failures.push(`progress metricsHead=${progress.dashboard.metricsHead} != metrics.head=${metrics.head}`);
}

const csvAsOf = csvMap.get('snapshot_as_of');
if (!csvAsOf) failures.push('CSV missing snapshot_as_of row');
else if (csvAsOf !== metrics.as_of) failures.push(`CSV as_of=${csvAsOf} != metrics.as_of=${metrics.as_of}`);

if (failures.length) {
  console.error('DASHBOARD CHECK FAILED');
  for (const f of failures) console.error(` - ${f}`);
  process.exit(1);
}

console.log('DASHBOARD: PASS');
if (legacyRetired) {
  console.log('legacy HTML retired -> docs/archive/board-20261208/PROJECT_STATUS.html（冻结快照，未参与等值比对）');
  console.log('current board: prototype/board/PROJECT-BASELINE.html | data: docs/board-data/*.json');
}
console.log(`metrics: ${requiredCsv.length}; csv rows: ${rows.length}`);
console.log(`weighted_delivery: ${csvMap.get('weighted_delivery')}%; 1:1: ${csvMap.get('page_1to1_avg')}%`);
