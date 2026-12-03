#!/usr/bin/env node
/**
 * AutoTask progress: one machine state, one generated human block.
 *
 * Source of truth:
 *   - active *-tasks.json graphs
 *   - workflow/ui-1to1-closeout-state.json (gates/ready)
 *   - git HEAD/tag/tracked files
 *   - referenced evidence paths (tracked E1 required; local E0 allowed missing)
 *   - workflow/metrics.json (single current metrics object)
 *
 * Generated:
 *   - workflow/progress-state.json
 *   - PROGRESS.md auto block between progress:auto:begin/end
 *
 * Usage:
 *   node tools/progress.js          # regenerate
 *   node tools/progress.js --check  # fail if generated files are stale
 */
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const root = path.resolve(__dirname, '..');
const checkOnly = process.argv.includes('--check');
const failures = [];

const progressFile = 'workflow/progress-state.json';
const progressDoc = 'docs/00-canon/PROGRESS.md';
const uiStateFile = 'workflow/ui-1to1-closeout-state.json';
const metricsFile = 'workflow/metrics.json';
const graphs = [
  { name: 'repo-consolidation', file: 'workflow/repo-consolidation-tasks.json' },
  { name: 'ui-1to1-closeout', file: 'workflow/ui-1to1-closeout-tasks.json' },
];

function readText(rel) {
  return fs.readFileSync(path.join(root, rel), 'utf8');
}

function readJson(rel) {
  return JSON.parse(readText(rel));
}

function git(args) {
  return execFileSync('git', args, { cwd: root, encoding: 'utf8' }).trim();
}

function countStatuses(tasks) {
  const counts = { done: 0, doing: 0, todo: 0, blocked: 0, other: 0 };
  for (const task of tasks) {
    const status = String(task.status || 'other');
    counts[status] = (counts[status] || 0) + 1;
  }
  return {
    total: tasks.length,
    done: counts.done,
    doing: counts.doing,
    todo: counts.todo,
    blocked: counts.blocked,
    other: counts.other,
  };
}

function isEvidencePath(value) {
  if (typeof value !== 'string') return false;
  if (!value || /\s/.test(value)) return false;
  if (!/^(app|design|docs|shared-library|tasker-engine|tools|workflow)\//.test(value)) return false;
  if (value.includes('=')) return false;
  return true;
}

function collectStateEvidence(uiState) {
  const refs = [];
  const visit = (value) => {
    if (Array.isArray(value)) value.forEach(visit);
    else if (value && typeof value === 'object') Object.values(value).forEach(visit);
    else if (isEvidencePath(value)) refs.push(value);
  };
  visit(uiState.evidence || {});
  return [...new Set(refs)].sort();
}

function readMetrics() {
  const data = readJson(metricsFile);
  const metrics = {};
  for (const [key, item] of Object.entries(data.metrics || {})) {
    metrics[key] = String(item.value);
  }
  return { data, metrics };
}

function buildState() {
  const head = git(['rev-parse', 'HEAD']);
  const shortHead = git(['rev-parse', '--short', 'HEAD']);
  const branch = git(['branch', '--show-current']);
  // Use the nearest reachable tag, not only tags pointing at HEAD: progress-state is
  // committed after the tagged delivery, so an exact-tag lookup would immediately go null.
  let tag = null;
  try {
    tag = git(['describe', '--tags', '--abbrev=0']) || null;
  } catch {
    tag = null;
  }
  let tagCommit = null;
  if (tag) {
    try {
      tagCommit = git(['rev-list', '-n', '1', tag]);
    } catch {
      tagCommit = null;
    }
  }

  const trackedFiles = git(['ls-files']).split(/\r?\n/).filter(Boolean);
  const tracked = trackedFiles.length;
  const trackedSet = new Set(trackedFiles);
  const graphStates = [];
  for (const graph of graphs) {
    const data = readJson(graph.file);
    const counts = countStatuses(data.tasks || []);
    if (counts.other > 0) failures.push(`${graph.file}: unknown task status count ${counts.other}`);
    graphStates.push({ name: graph.name, file: graph.file, ...counts });
  }

  const uiState = readJson(uiStateFile);
  const uiGraph = graphStates.find((g) => g.name === 'ui-1to1-closeout');
  if (uiState.counts) {
    for (const key of ['total', 'done', 'doing', 'todo', 'blocked']) {
      if (uiState.counts[key] !== uiGraph[key]) {
        failures.push(`${uiStateFile}: counts.${key}=${uiState.counts[key]} != tasks.${key}=${uiGraph[key]}`);
      }
    }
  }

  const evidenceRefs = collectStateEvidence(uiState);
  const trackedEvidence = evidenceRefs.filter((rel) => trackedSet.has(rel));
  const localEvidence = evidenceRefs.filter((rel) => !trackedSet.has(rel));
  const missingTracked = trackedEvidence.filter((rel) => !fs.existsSync(path.join(root, rel)));
  const missingLocal = localEvidence.filter((rel) => !fs.existsSync(path.join(root, rel)));
  const metricsData = readMetrics();

  return {
    schema: 'autotask.progress/v1',
    source: {
      head,
      shortHead,
      branch,
      tag,
      tagCommit,
      tracked,
    },
    taskGraphs: graphStates,
    gates: uiState.gates || {},
    ready: uiState.ready || [],
    evidence: {
      refs: evidenceRefs,
      tracked: trackedEvidence,
      local: localEvidence,
      missing: [...missingTracked, ...missingLocal],
      missingTracked,
      missingLocal,
    },
    dashboard: {
      source: metricsFile,
      asOf: metricsData.data.as_of,
      metricsHead: metricsData.data.head,
      metrics: metricsData.metrics,
    },
  };
}

function renderDocBlock(state) {
  const graphText = state.taskGraphs
    .map((g) => `\`${g.name}\` ${g.done}/${g.total} done, ${g.doing} doing, ${g.todo} todo`)
    .join('；');
  const gateText = Object.entries(state.gates)
    .map(([gate, status]) => `${gate} ${status}`)
    .join(' / ');
  const requiredPresent = state.evidence.tracked.length - state.evidence.missingTracked.length;
  const localPresent = state.evidence.local.length - state.evidence.missingLocal.length;
  const metrics = state.dashboard.metrics;
  const metricText = [
    `JVM ${metrics.jvm_tests || '—'}`,
    `lint ${metrics.lint_errors || '—'}/${metrics.lint_warnings || '—'}`,
    `1:1 ${metrics.page_1to1_pass || '—'}/14 达标`,
    `加权 ${metrics.weighted_delivery || '—'}%`,
  ].join(' · ');
  const missingTrackedText = state.evidence.missingTracked.length
    ? `；缺失 ${state.evidence.missingTracked.join(', ')}`
    : '';
  return [
    '<!-- progress:auto:begin -->',
    '> **自动进度（唯一机器源）**：`workflow/progress-state.json`；生成 `node tools/progress.js`；校验 `node tools/progress.js --check`。',
    `> HEAD \`${state.source.shortHead}\`（生成锚点）· tag \`${state.source.tag || '—'}\` · TRACKED \`${state.source.tracked}\``,
    `> 任务图：${graphText}`,
    `> Gate：${gateText}`,
    `> 指标：${metricText}（源 \`workflow/metrics.json\`）`,
    `> 证据：入库 ${requiredPresent}/${state.evidence.tracked.length} 存在（冷启动必查）；本机 E0 ${localPresent}/${state.evidence.local.length}（构建产物，允许缺失）${missingTrackedText}`,
    '<!-- progress:auto:end -->',
  ].join('\n');
}

function replaceDocBlock(text, block) {
  const re = /<!-- progress:auto:begin -->[\s\S]*?<!-- progress:auto:end -->/;
  const eol = text.includes('\r\n') ? '\r\n' : '\n';
  const normalizedBlock = block.split('\n').join(eol);
  if (re.test(text)) return text.replace(re, normalizedBlock);
  const firstNewline = text.indexOf('\n');
  if (firstNewline === -1) return `${text}${eol}${normalizedBlock}${eol}`;
  return `${text.slice(0, firstNewline + 1)}${eol}${normalizedBlock}${eol}${text.slice(firstNewline + 1)}`;
}

function staleActiveRefs() {
  const files = ['AGENTS.md', 'README.md', 'docs/RELEASE.md', 'workflow/README.md'];
  const patterns = [
    ['removed repo-hygiene graph', 'repo-hygiene-tasks.json'],
    ['removed ui-platform-v2 graph', 'ui-platform-v2-tasks.json'],
  ];
  const hits = [];
  for (const rel of files) {
    if (!fs.existsSync(path.join(root, rel))) continue;
    const text = readText(rel);
    for (const [label, needle] of patterns) {
      if (text.includes(needle)) hits.push(`${label}: ${rel}`);
    }
  }
  return hits;
}

const state = buildState();

function withoutGenerationAnchor(value) {
  const copy = JSON.parse(JSON.stringify(value));
  delete copy.source.head;
  delete copy.source.shortHead;
  delete copy.source.tag;
  delete copy.source.tagCommit;
  return copy;
}

function isAncestor(rev) {
  try {
    execFileSync('git', ['merge-base', '--is-ancestor', rev, 'HEAD'], { cwd: root });
    return true;
  } catch {
    return false;
  }
}

if (checkOnly) {
  let existing = null;
  if (!fs.existsSync(path.join(root, progressFile))) {
    failures.push(`missing ${progressFile}; run node tools/progress.js`);
  } else {
    existing = readJson(progressFile);
    // HEAD/tag are generation anchors: a state file cannot contain the hash of the
    // commit that adds it. Compare everything else exactly, and require the anchor
    // to remain an ancestor of the current HEAD.
    if (JSON.stringify(withoutGenerationAnchor(existing)) !==
        JSON.stringify(withoutGenerationAnchor(state))) {
      failures.push(`${progressFile} is stale; run node tools/progress.js`);
    }
    if (existing.source && existing.source.head && !isAncestor(existing.source.head)) {
      failures.push(`${progressFile}: head ${existing.source.head} is not an ancestor of HEAD`);
    }
    if (existing.source && existing.source.tag && existing.source.tagCommit) {
      if (!isAncestor(existing.source.tagCommit)) {
        failures.push(`${progressFile}: tagCommit ${existing.source.tagCommit} is not an ancestor of HEAD`);
      }
    }
  }

  const doc = readText(progressDoc).replace(/\r\n/g, '\n');
  const match = doc.match(/<!-- progress:auto:begin -->[\s\S]*?<!-- progress:auto:end -->/);
  if (!match || !existing || match[0] !== renderDocBlock(existing)) {
    failures.push(`${progressDoc} auto block is stale; run node tools/progress.js`);
  }

  const uiState = readJson(uiStateFile);
  if (uiState.head && !isAncestor(uiState.head)) {
    failures.push(`${uiStateFile}: head ${uiState.head} is not an ancestor of HEAD`);
  }

  if (state.evidence.missingTracked.length) {
    failures.push(`missing required evidence: ${state.evidence.missingTracked.join(', ')}`);
  }
  if (state.evidence.missingLocal.length) {
    console.warn(`WARN local E0 evidence missing (allowed): ${state.evidence.missingLocal.join(', ')}`);
  }

  const metrics = readJson(metricsFile);
  if (!metrics.as_of) failures.push(`${metricsFile}: missing as_of`);
  if (!metrics.head) failures.push(`${metricsFile}: missing head`);
  if (metrics.head && !isAncestor(metrics.head)) {
    failures.push(`${metricsFile}: head ${metrics.head} is not an ancestor of HEAD`);
  }
  if (existing && existing.dashboard && existing.dashboard.metricsHead !== metrics.head) {
    failures.push(`${progressFile}: dashboard.metricsHead=${existing.dashboard.metricsHead} != metrics.head=${metrics.head}`);
  }
  for (const hit of staleActiveRefs()) failures.push(`stale active reference: ${hit}`);

  if (failures.length) {
    console.error('PROGRESS CHECK FAILED');
    for (const failure of failures) console.error(`  - ${failure}`);
    process.exit(1);
  }
  console.log('PROGRESS CHECK: PASS');
} else {
  fs.writeFileSync(path.join(root, progressFile), `${JSON.stringify(state, null, 2)}\n`);
  const doc = readText(progressDoc);
  fs.writeFileSync(path.join(root, progressDoc), replaceDocBlock(doc, renderDocBlock(state)));
  console.log('PROGRESS: WROTE');
}

console.log(`HEAD: ${state.source.shortHead}`);
for (const graph of state.taskGraphs) {
  console.log(`${graph.name}: ${graph.done}/${graph.total} done, ${graph.doing} doing, ${graph.todo} todo, ${graph.blocked} blocked`);
}
console.log(`gates: ${Object.entries(state.gates).map(([k, v]) => `${k}=${v}`).join(' ')}`);
console.log(`evidence: tracked ${state.evidence.tracked.length - state.evidence.missingTracked.length}/${state.evidence.tracked.length} present; local E0 ${state.evidence.local.length - state.evidence.missingLocal.length}/${state.evidence.local.length}`);
if (failures.length) {
  console.error('BUILD STATE FAILED');
  for (const failure of failures) console.error(`  - ${failure}`);
  process.exit(1);
}
