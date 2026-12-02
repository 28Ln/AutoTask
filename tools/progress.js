#!/usr/bin/env node
/**
 * AutoTask progress: one machine state, one generated human block.
 *
 * Source of truth:
 *   - active *-tasks.json graphs
 *   - workflow/ui-1to1-closeout-state.json (gates/ready)
 *   - git HEAD/tag/tracked files
 *   - referenced evidence paths
 *   - dashboard CSV snapshot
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
const dashboardCsv = 'docs/exports/AutoTask-progress-2026-12-02.csv';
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

function readDashboardMetrics() {
  const rows = readText(dashboardCsv).trim().split(/\r?\n/).slice(1);
  const metrics = {};
  for (const line of rows) {
    const parts = line.split(',');
    if (parts.length < 3) continue;
    metrics[parts[0]] = parts[2];
  }
  return metrics;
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

  const tracked = git(['ls-files']).split(/\r?\n/).filter(Boolean).length;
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
  const missingEvidence = evidenceRefs.filter((rel) => !fs.existsSync(path.join(root, rel)));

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
      missing: missingEvidence,
    },
    dashboard: {
      csv: dashboardCsv,
      metrics: readDashboardMetrics(),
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
  const evidencePresent = state.evidence.refs.length - state.evidence.missing.length;
  return [
    '<!-- progress:auto:begin -->',
    '> **自动进度（唯一机器源）**：`workflow/progress-state.json`；生成 `node tools/progress.js`；校验 `node tools/progress.js --check`。',
    `> HEAD \`${state.source.shortHead}\`（生成锚点）· tag \`${state.source.tag || '—'}\` · TRACKED \`${state.source.tracked}\``,
    `> 任务图：${graphText}`,
    `> Gate：${gateText}`,
    `> 证据：${evidencePresent}/${state.evidence.refs.length} 存在；缺失 ${state.evidence.missing.length}`,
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

  if (state.evidence.missing.length) {
    failures.push(`missing evidence: ${state.evidence.missing.join(', ')}`);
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
console.log(`evidence: ${state.evidence.refs.length - state.evidence.missing.length}/${state.evidence.refs.length} present`);
if (failures.length) {
  console.error('BUILD STATE FAILED');
  for (const failure of failures) console.error(`  - ${failure}`);
  process.exit(1);
}
