#!/usr/bin/env node
/**
 * Freshness gate.
 *
 * A green consistency check is not enough: the same stale number can appear in
 * the dashboard, CSV and progress-state and still be wrong. This gate checks:
 *   - metrics.json has as_of/head/source/evidence_tier for every claim;
 *   - as_of is not older than 3 days and head is an ancestor of HEAD;
 *   - progress-state, CSV and HTML carry the same values as metrics.json;
 *   - gates/task counts match the task graphs;
 *   - current canon/entry docs do not still contain the old 12-02 numbers.
 *
 * Usage:
 *   node tools/check_freshness.js
 */
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const root = path.resolve(__dirname, '..');
const failures = [];
const metricsFile = 'workflow/metrics.json';

function readText(rel) {
  return fs.readFileSync(path.join(root, rel), 'utf8');
}
function readJson(rel) {
  return JSON.parse(readText(rel));
}

if (!fs.existsSync(path.join(root, metricsFile))) {
  console.error(`FRESHNESS CHECK FAILED\n  - missing ${metricsFile}`);
  process.exit(1);
}
const metrics = readJson(metricsFile);

if (metrics.schema !== 'autotask.metrics/v1') failures.push(`${metricsFile}: schema must be autotask.metrics/v1`);
if (!metrics.as_of) failures.push(`${metricsFile}: missing as_of`);
if (!metrics.head) failures.push(`${metricsFile}: missing head`);

if (metrics.as_of) {
  const asOf = Date.parse(`${metrics.as_of}T00:00:00+08:00`);
  if (Number.isNaN(asOf)) {
    failures.push(`${metricsFile}: invalid as_of ${metrics.as_of}`);
  } else {
    const days = Math.floor((Date.now() - asOf) / 86400000);
    if (days < 0) failures.push(`${metricsFile}: as_of ${metrics.as_of} is in the future`);
    else if (days > 3) failures.push(`${metricsFile}: as_of ${metrics.as_of} is ${days} days old (max 3)`);
  }
}

if (metrics.head) {
  try {
    execFileSync('git', ['merge-base', '--is-ancestor', metrics.head, 'HEAD'], { cwd: root });
  } catch {
    failures.push(`${metricsFile}: head ${metrics.head} is not an ancestor of HEAD`);
  }
}

const required = [
  'weighted_delivery',
  'page_function_avg',
  'page_1to1_avg',
  'page_1to1_pass',
  'state_coverage',
  'production_state_evidence',
  'route_coverage',
  'sheet_parity',
  'icon_mapping',
  'motion_keyframes',
  'skeleton_pages',
  'full_chain',
  'real_e2e',
  'preset_business',
  'build_pass',
  'jvm_tests',
  'jvm_failures',
  'lint_errors',
  'lint_warnings',
  'design_single_source',
  'active_task_graphs',
  'repo_hygiene',
  'governance_checks',
  'standard_status',
  'evidence_required_present',
  'evidence_local_e0',
  'ui_tasks_done',
  'ui_tasks_doing',
  'ui_tasks_todo',
  'repo_tasks_done',
  'repo_tasks_total',
];

for (const key of required) {
  const item = metrics.metrics && metrics.metrics[key];
  if (!item) {
    failures.push(`${metricsFile}: missing metric ${key}`);
    continue;
  }
  if (item.value === undefined || item.value === null || item.value === '') {
    failures.push(`${metricsFile}: ${key} has no value`);
  }
  if (!item.source) failures.push(`${metricsFile}: ${key} has no source`);
  if (!/^E[0-3]$/.test(String(item.evidence_tier || ''))) {
    failures.push(`${metricsFile}: ${key} has invalid evidence_tier ${item.evidence_tier}`);
  }
}

function stringValue(key) {
  return String(metrics.metrics[key].value);
}

const progress = readJson('workflow/progress-state.json');
const progressMetrics = (progress.dashboard && progress.dashboard.metrics) || {};
for (const key of required) {
  if (progressMetrics[key] !== stringValue(key)) {
    failures.push(`progress-state ${key}=${progressMetrics[key]} != metrics=${stringValue(key)}`);
  }
}
if (progress.dashboard && progress.dashboard.metricsHead !== metrics.head) {
  failures.push(`progress-state metricsHead=${progress.dashboard.metricsHead} != metrics.head=${metrics.head}`);
}

const csvRows = readText('docs/exports/AutoTask-progress-2026-12-02.csv').trim().split(/\r?\n/).slice(1);
const csvMap = new Map();
for (const line of csvRows) {
  const parts = line.split(',');
  if (parts.length >= 3) csvMap.set(parts[0], parts[2]);
}
for (const key of required) {
  if (csvMap.get(key) !== stringValue(key)) {
    failures.push(`CSV ${key}=${csvMap.get(key)} != metrics=${stringValue(key)}`);
  }
}
if (csvMap.get('snapshot_as_of') !== metrics.as_of) {
  failures.push(`CSV snapshot_as_of=${csvMap.get('snapshot_as_of')} != metrics.as_of=${metrics.as_of}`);
}

const html = readText('docs/PROJECT_STATUS.html');
const htmlMetrics = new Map();
const re = /data-metric="([^"]+)"\s+data-value="([^"]+)"/g;
let match;
while ((match = re.exec(html))) htmlMetrics.set(match[1], match[2]);
const requiredHtml = [
  'weighted_delivery',
  'page_function_avg',
  'page_1to1_avg',
  'page_1to1_pass',
  'state_coverage',
  'route_coverage',
  'full_chain',
  'real_e2e',
  'build_pass',
  'jvm_tests',
  'design_single_source',
  'repo_hygiene',
];
for (const key of requiredHtml) {
  if (!htmlMetrics.has(key)) failures.push(`HTML missing metric ${key}`);
  else if (htmlMetrics.get(key) !== stringValue(key)) {
    failures.push(`HTML ${key}=${htmlMetrics.get(key)} != metrics=${stringValue(key)}`);
  }
}
const htmlAsOf = /<meta\s+name="snapshot-as-of"\s+content="([^"]+)"/.exec(html);
if (!htmlAsOf) failures.push('HTML missing snapshot-as-of meta');
else if (htmlAsOf[1] !== metrics.as_of) failures.push(`HTML as_of=${htmlAsOf[1]} != metrics.as_of=${metrics.as_of}`);

const uiState = readJson('workflow/ui-1to1-closeout-state.json');
for (const [gate, status] of Object.entries(metrics.gates || {})) {
  if ((uiState.gates || {})[gate] !== status) {
    failures.push(`ui-state gate ${gate}=${(uiState.gates || {})[gate]} != metrics=${status}`);
  }
}

function countTasks(rel) {
  const tasks = readJson(rel).tasks || [];
  const counts = { total: tasks.length, done: 0, doing: 0, todo: 0, blocked: 0 };
  for (const task of tasks) {
    if (counts[task.status] !== undefined) counts[task.status] += 1;
  }
  return counts;
}
for (const [name, rel] of [
  ['repo', 'workflow/repo-consolidation-tasks.json'],
  ['ui', 'workflow/ui-1to1-closeout-tasks.json'],
]) {
  const counts = countTasks(rel);
  for (const key of ['total', 'done', 'doing', 'todo', 'blocked']) {
    const expected = metrics.task_graphs && metrics.task_graphs[name] && metrics.task_graphs[name][key];
    if (counts[key] !== expected) {
      failures.push(`${rel}: ${key}=${counts[key]} != metrics.task_graphs.${name}.${key}=${expected}`);
    }
  }
}

const currentDocs = [
  'AGENTS.md',
  'docs/00-canon/INDEX.md',
  'docs/00-canon/TRUTH.md',
  'docs/governance/AI-HANDOFF.md',
];
const stalePatterns = [
  ['old tracked 1197', /\b1197\b/],
  ['old lint 607', /\b607\b/],
  ['old weighted 69%', /\b69\s*%/],
  ['old page function 86%', /\b86\s*%/],
  ['old production evidence 22/84', /\b22\/84\b/],
  ['old G1 DOING', /\bG1\s+DOING\b/i],
  ['old tracked 1282', /\b1282\b/],
  ['old first task R1', /第一件事[^\n]*R1/],
  ['old R4 freeze', /R4\s*前/],
  ['old R4 pending', /R4\s*(待做|进行中)/],
];
for (const rel of currentDocs) {
  const file = path.join(root, rel);
  if (!fs.existsSync(file)) {
    failures.push(`missing current doc: ${rel}`);
    continue;
  }
  const lines = readText(rel).split(/\r?\n/);
  for (let i = 0; i < lines.length; i += 1) {
    for (const [label, pattern] of stalePatterns) {
      if (pattern.test(lines[i])) {
        failures.push(`${rel}:${i + 1} ${label}: ${lines[i].trim().slice(0, 120)}`);
      }
    }
  }
}

if (failures.length) {
  console.error('FRESHNESS CHECK FAILED');
  for (const failure of failures) console.error(`  - ${failure}`);
  process.exit(1);
}
console.log('FRESHNESS: PASS');
console.log(`as_of: ${metrics.as_of}; head: ${metrics.head}; metrics: ${required.length}; docs: ${currentDocs.length}`);
