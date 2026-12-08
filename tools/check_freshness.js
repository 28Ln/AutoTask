#!/usr/bin/env node
/**
 * Freshness gate（2026-12-08 起的 head 语义 + board _inputs 防漂移）。
 *
 * head 语义（重要）：
 *   data JSON 顶层 `head` = 该数据“被测量/合并时”的 commit，允许落后于当前 HEAD；
 *   本门禁只校验 head 是 HEAD 的 ancestor（含相等），**不再要求等于 HEAD**。
 *   新鲜度不再靠“追上 HEAD”，而是靠 `_inputs` 记录的输入文件 sha256 与磁盘是否一致。
 *
 * 本门禁校验：
 *   1. workflow/metrics.json 已标 status=historical / superseded_by：只校验它存在、可解析、
 *      schema/as_of/head 自洽、31 个必备指标条目内部完整（value/source/evidence_tier）。
 *      它不再是当前指标源，故不再与 progress-state/CSV/PROJECT_STATUS.html/ui-state/task graphs 做等值比对
 *      （那些派生视图由 tools/progress.js、tools/board/validate_data.py、generate_baseline.py 各自门禁负责）。
 *   2. docs/board/data/*.json 的 `_inputs`（输入文件相对路径 + sha256）：逐个重算比对；
 *      缺失/不一致 -> FAIL，并提示 `run python tools/board/refresh.py`。
 *   3. 每个 board JSON 的顶层 head（若有）是 HEAD 的 ancestor（含相等）。
 *   4. 当前入口/真值文档不含已废弃的旧数字字面量（历史归档 EVIDENCE/ 不扫）。
 *
 * 输出契约（勿破坏）：
 *   成功首行固定 `FRESHNESS: PASS`，随后 key=value 摘要；失败打印 `FRESHNESS CHECK FAILED` 并 exit 1。
 *   调用方：.github/workflows/android.yml、scripts/governance/check_all.ps1（只看退出码与首行 token）。
 *
 * Usage:
 *   node tools/check_freshness.js
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { execFileSync } = require('child_process');

const root = path.resolve(__dirname, '..');
const failures = [];
const metricsFile = 'workflow/metrics.json';
const boardDataDir = path.join(root, 'docs', 'board', 'data');

function readText(rel) {
  return fs.readFileSync(path.join(root, rel), 'utf8');
}
function readJson(rel) {
  return JSON.parse(readText(rel));
}
function sha256File(absPath) {
  return crypto.createHash('sha256').update(fs.readFileSync(absPath)).digest('hex');
}
function isAncestorOfHead(head) {
  try {
    execFileSync('git', ['merge-base', '--is-ancestor', head, 'HEAD'], { cwd: root, stdio: 'ignore' });
    return true;
  } catch {
    return false;
  }
}

// ---------------------------------------------------------------- 1. metrics（historical 降级：只校验存在且自洽）
if (!fs.existsSync(path.join(root, metricsFile))) {
  console.error(`FRESHNESS CHECK FAILED\n  - missing ${metricsFile}`);
  process.exit(1);
}
const metrics = readJson(metricsFile);

if (metrics.schema !== 'autotask.metrics/v1') failures.push(`${metricsFile}: schema must be autotask.metrics/v1`);
if (metrics.status !== 'historical') {
  failures.push(`${metricsFile}: status must be "historical"（该文件已降级为历史快照，当前指标源是 docs/board/data/*.json）`);
}
if (!metrics.superseded_by) {
  failures.push(`${metricsFile}: 缺少 superseded_by（应指向 docs/board/data/*.json）`);
}
if (!metrics.as_of) failures.push(`${metricsFile}: missing as_of`);
if (!metrics.head) failures.push(`${metricsFile}: missing head`);

// historical 快照：as_of 只要求可解析、不在未来；不再做“3 天过期”硬失败。
if (metrics.as_of) {
  const asOf = Date.parse(`${metrics.as_of}T00:00:00+08:00`);
  if (Number.isNaN(asOf)) failures.push(`${metricsFile}: invalid as_of ${metrics.as_of}`);
  else if (asOf > Date.now() + 86400000) failures.push(`${metricsFile}: as_of ${metrics.as_of} is in the future`);
}

// head 只做 ancestor（含相等）校验，不要求等于 HEAD。
if (metrics.head && !isAncestorOfHead(metrics.head)) {
  failures.push(`${metricsFile}: head ${metrics.head} is not an ancestor of HEAD`);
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

// 内部自洽：每个必备指标条目有 value/source/合法 evidence_tier（不再与派生视图等值比对）。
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

// ---------------------------------------------------------------- 2. board 数据新鲜度（_inputs digest）
let boardFileCount = 0;
let boardInputCount = 0;
const boardHeads = [];

if (!fs.existsSync(boardDataDir)) {
  failures.push(`missing board data dir: docs/board/data`);
} else {
  const boardFiles = fs.readdirSync(boardDataDir).filter((f) => f.endsWith('.json')).sort();
  for (const file of boardFiles) {
    const rel = `docs/board/data/${file}`;
    let data;
    try {
      data = readJson(rel);
    } catch (e) {
      failures.push(`${rel}: JSON 解析失败：${e.message}`);
      continue;
    }
    boardFileCount += 1;

    // 顶层 head：ancestor（含相等）即可，允许落后 HEAD。
    if (data.head) {
      boardHeads.push(`${file}=${data.head}`);
      if (!isAncestorOfHead(data.head)) {
        failures.push(`${rel}: head ${data.head} is not an ancestor of HEAD（head=测量时 commit，允许落后，但必须在当前历史上）`);
      }
    }

    const inputs = data._inputs;
    if (!Array.isArray(inputs) || inputs.length === 0) {
      failures.push(`${rel}: 缺少 _inputs（输入文件 sha256 清单）；请运行 python tools/board/refresh.py`);
      continue;
    }
    for (const entry of inputs) {
      boardInputCount += 1;
      if (!entry || typeof entry.path !== 'string' || typeof entry.sha256 !== 'string') {
        failures.push(`${rel}: _inputs 条目非法（需 {path, sha256}）：${JSON.stringify(entry)}`);
        continue;
      }
      const abs = path.join(root, entry.path);
      if (!fs.existsSync(abs)) {
        failures.push(`${rel}: _inputs 引用的输入文件不存在：${entry.path}；请运行 python tools/board/refresh.py`);
        continue;
      }
      const actual = sha256File(abs);
      if (actual.toLowerCase() !== String(entry.sha256).toLowerCase()) {
        failures.push(
          `${rel}: 输入 digest 不一致：${entry.path}\n` +
          `        recorded=${String(entry.sha256).slice(0, 16)}… actual=${actual.slice(0, 16)}…\n` +
          `        输入已变化但看板数据未刷新；请运行 python tools/board/refresh.py`,
        );
      }
    }
  }
}

// ---------------------------------------------------------------- 3. 当前文档旧数字扫描（独立文档漂移门禁，保留）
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
  ['old G1 PASS', /\bG1\s+PASS\b/i],
  ['old tracked 1282', /\b1282\b/],
  ['old first task R1', /第一件事[^\n]*R1/],
  ['old R4 freeze', /R4\s*前/],
  ['old R4 pending', /R4\s*(待做|进行中)/],
];
let staleDocHits = 0;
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
        staleDocHits += 1;
        failures.push(`${rel}:${i + 1} ${label}: ${lines[i].trim().slice(0, 120)}`);
      }
    }
  }
}

// ---------------------------------------------------------------- 输出
if (failures.length) {
  console.error('FRESHNESS CHECK FAILED');
  for (const failure of failures) console.error(`  - ${failure}`);
  process.exit(1);
}
console.log('FRESHNESS: PASS');
console.log(
  `metrics: status=${metrics.status} as_of=${metrics.as_of} head=${metrics.head} required=${required.length}`,
);
console.log(`board: files=${boardFileCount} inputs=${boardInputCount} heads=${boardHeads.join(',') || 'none'}`);
console.log(`docs_stale: ${staleDocHits}`);
