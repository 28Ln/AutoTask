#!/usr/bin/env node
/**
 * Dashboard / CSV / progress consistency gate.
 *
 * Source of current metrics: workflow/metrics.json.
 * The HTML and CSV are derived snapshots; progress-state copies the same values.
 * This gate rejects both value drift and stale snapshots.
 */
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const htmlPath = path.join(root, 'docs/PROJECT_STATUS.html');
const csvPath = path.join(root, 'docs/exports/AutoTask-progress-2026-12-02.csv');
const progressPath = path.join(root, 'workflow/progress-state.json');
const metricsPath = path.join(root, 'workflow/metrics.json');
const failures = [];

for (const [label, file] of [
  ['docs/PROJECT_STATUS.html', htmlPath],
  ['docs/exports/AutoTask-progress-2026-12-02.csv', csvPath],
  ['workflow/progress-state.json', progressPath],
  ['workflow/metrics.json', metricsPath],
]) {
  if (!fs.existsSync(file)) failures.push(`missing ${label}`);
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

const htmlMetrics = new Map();
const re = /data-metric="([^"]+)"\s+data-value="([^"]+)"/g;
let m;
while ((m = re.exec(html))) {
  if (htmlMetrics.has(m[1]) && htmlMetrics.get(m[1]) !== m[2]) {
    failures.push(`duplicate metric with different values: ${m[1]}`);
  }
  htmlMetrics.set(m[1], m[2]);
}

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

const progressMetrics = (progress.dashboard && progress.dashboard.metrics) || {};
for (const key of requiredCsv) {
  if (progressMetrics[key] !== metricMap.get(key)) {
    failures.push(`metric drift ${key}: metrics=${metricMap.get(key)} progress=${progressMetrics[key]}`);
  }
}
if (progress.dashboard && progress.dashboard.metricsHead !== metrics.head) {
  failures.push(`progress metricsHead=${progress.dashboard.metricsHead} != metrics.head=${metrics.head}`);
}

const htmlAsOf = /<meta\s+name="snapshot-as-of"\s+content="([^"]+)"/.exec(html);
if (!htmlAsOf) failures.push('HTML missing <meta name="snapshot-as-of">');
else if (htmlAsOf[1] !== metrics.as_of) failures.push(`HTML as_of=${htmlAsOf[1]} != metrics.as_of=${metrics.as_of}`);
const csvAsOf = csvMap.get('snapshot_as_of');
if (!csvAsOf) failures.push('CSV missing snapshot_as_of row');
else if (csvAsOf !== metrics.as_of) failures.push(`CSV as_of=${csvAsOf} != metrics.as_of=${metrics.as_of}`);

const pageRows = (html.match(/data-score="\d+"/g) || []).length;
if (pageRows !== 14) failures.push(`expected 14 page rows, got ${pageRows}`);

if (/(https?:)?\/\//.test(html.replace(/<!--[\s\S]*?-->/g, ''))) {
  failures.push('HTML must be self-contained: external URL found');
}
if (!html.includes('docs/00-canon/')) failures.push('HTML must name the canonical source');
if (!html.includes('AutoTask-progress-2026-12-02.csv')) failures.push('HTML must name the CSV snapshot');
if (!html.includes('workflow/metrics.json')) failures.push('HTML must name workflow/metrics.json');

if (failures.length) {
  console.error('DASHBOARD CHECK FAILED');
  for (const f of failures) console.error(` - ${f}`);
  process.exit(1);
}

console.log('DASHBOARD: PASS');
console.log(`metrics: ${htmlMetrics.size}; csv rows: ${rows.length}; page rows: ${pageRows}`);
console.log(`weighted_delivery: ${csvMap.get('weighted_delivery')}%; 1:1: ${csvMap.get('page_1to1_avg')}%`);
