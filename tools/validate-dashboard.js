#!/usr/bin/env node
/**
 * Dashboard / CSV consistency gate.
 *
 * The HTML is the visual snapshot; the CSV is the machine-readable export.
 * Both must carry the same values for the metrics that make delivery claims.
 */
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const htmlPath = path.join(root, 'docs/PROJECT_STATUS.html');
const csvPath = path.join(root, 'docs/exports/AutoTask-progress-2026-12-02.csv');
const progressPath = path.join(root, 'workflow/progress-state.json');
const failures = [];

if (!fs.existsSync(htmlPath)) failures.push('missing docs/PROJECT_STATUS.html');
if (!fs.existsSync(csvPath)) failures.push('missing docs/exports/AutoTask-progress-2026-12-02.csv');
if (!fs.existsSync(progressPath)) failures.push('missing workflow/progress-state.json');
if (failures.length) {
  console.error(failures.join('\n'));
  process.exit(1);
}

const html = fs.readFileSync(htmlPath, 'utf8');
const csv = fs.readFileSync(csvPath, 'utf8').trim().split(/\r?\n/);
const rows = csv.slice(1).map(line => {
  const parts = line.split(',');
  return { metric: parts[0], label: parts[1], value: parts[2], unit: parts[3], source: parts[4] };
});

const csvMap = new Map(rows.map(r => [r.metric, r.value]));
const htmlMetrics = new Map();
const re = /data-metric="([^"]+)"\s+data-value="([^"]+)"/g;
let m;
while ((m = re.exec(html))) {
  if (htmlMetrics.has(m[1]) && htmlMetrics.get(m[1]) !== m[2]) {
    failures.push(`duplicate metric with different values: ${m[1]}`);
  }
  htmlMetrics.set(m[1], m[2]);
}

const required = [
  'weighted_delivery',
  'page_1to1_avg',
  'page_1to1_pass',
  'jvm_tests',
  'route_coverage',
  'state_coverage',
  'full_chain',
  'real_e2e',
  'build_pass',
];
for (const key of required) {
  if (!csvMap.has(key)) failures.push(`CSV missing metric: ${key}`);
  if (!htmlMetrics.has(key)) failures.push(`HTML missing metric: ${key}`);
  if (csvMap.has(key) && htmlMetrics.has(key) && csvMap.get(key) !== htmlMetrics.get(key)) {
    failures.push(`metric mismatch ${key}: csv=${csvMap.get(key)} html=${htmlMetrics.get(key)}`);
  }
}

if (fs.existsSync(progressPath)) {
  const progress = JSON.parse(fs.readFileSync(progressPath, 'utf8'));
  const progressMetrics = (progress.dashboard && progress.dashboard.metrics) || {};
  for (const key of required) {
    if (csvMap.has(key) && progressMetrics[key] !== csvMap.get(key)) {
      failures.push(`metric drift ${key}: csv=${csvMap.get(key)} progress=${progressMetrics[key]}`);
    }
  }
}

const pageRows = (html.match(/data-score="\d+"/g) || []).length;
if (pageRows !== 14) failures.push(`expected 14 page rows, got ${pageRows}`);

if (/(https?:)?\/\//.test(html.replace(/<!--[\s\S]*?-->/g, ''))) {
  failures.push('HTML must be self-contained: external URL found');
}
if (!html.includes('docs/00-canon/')) failures.push('HTML must name the canonical source');
if (!html.includes('AutoTask-progress-2026-12-02.csv')) failures.push('HTML must name the CSV snapshot');

if (failures.length) {
  console.error('DASHBOARD CHECK FAILED');
  for (const f of failures) console.error(` - ${f}`);
  process.exit(1);
}

console.log(`DASHBOARD: PASS`);
console.log(`metrics: ${htmlMetrics.size}; csv rows: ${rows.length}; page rows: ${pageRows}`);
console.log(`weighted_delivery: ${csvMap.get('weighted_delivery')}%; 1:1: ${csvMap.get('page_1to1_avg')}%`);
