#!/usr/bin/env node
/**
 * Repo hygiene gate for AutoTask.
 *
 * Fails when generated/IDE/agent-local files are tracked, canonical docs are
 * missing/duplicated, or active workflow files are missing. Warnings are
 * reported separately and do not fail the gate until the owning task lands.
 */
const fs = require('fs');
const path = require('path');
const { execSync } = require('child_process');

const root = path.resolve(__dirname, '..');
const failures = [];
const warnings = [];

const required = [
  'AGENTS.md',
  'docs/00-canon/INDEX.md',
  'docs/00-canon/BLUEPRINT.md',
  'docs/00-canon/TRUTH.md',
  'docs/00-canon/LEDGER.md',
  'docs/00-canon/PROGRESS.md',
  'design/final/autotask-ui-final-v2.html',
  'design/final/UI_SPEC.md',
  'design/final/ANDROID_1TO1_COMPOSITION.md',
  'workflow/repo-consolidation.yaml',
  'workflow/repo-consolidation-tasks.json',
  'workflow/ui-1to1-closeout.yaml',
  'workflow/ui-1to1-closeout-tasks.json',
  'workflow/progress-state.json',
  'tools/progress.js',
];
for (const rel of required) {
  if (!fs.existsSync(path.join(root, rel))) failures.push(`missing required: ${rel}`);
}

const tracked = execSync('git ls-files', { cwd: root, encoding: 'utf8' })
  .split('\n').map(s => s.trim()).filter(Boolean);

const forbidden = [
  ['build output', /(^|\/)build\//],
  ['.gradle cache', /^\.gradle\//],
  ['.kotlin cache', /^\.kotlin\//],
  ['.idea project files', /^\.idea\//],
  ['local.properties', /^local\.properties$/],
  ['keystore / jks', /\.(jks|keystore)$/],
  ['.claude local skills', /^\.claude\//],
  ['.agents local skills', /^\.agents\//],
  ['skills-lock.json', /^skills-lock\.json$/],
  ['debug.keystore', /(^|\/)debug\.keystore$/],
  ['old design variants', /^design\/(archive|ui-variants)\//],
  ['old prototype v1', /^design\/final\/autotask-ui-final\.html$/],
  ['packaged design zip', /^design\/final\/autotask-ui-kit\.zip$/],
  ['design manifest duplicate', /^design\/final\/MANIFEST\.json$/],
  ['old UI task graph', /^workflow\/ui-platform-v2/],
  ['old repo-hygiene graph', /^workflow\/repo-hygiene/],
  ['old delivery state', /^workflow\/delivery-state\.json$/],
  ['old delivery prompts', /^workflow\/(AUTOTASK_|CLAUDE_CODE_)/],
];
for (const [label, re] of forbidden) {
  const hits = tracked.filter(f => re.test(f));
  if (hits.length) failures.push(`tracked ${label}: ${hits.slice(0, 8).join(', ')}${hits.length > 8 ? ` (+${hits.length - 8})` : ''}`);
}

// Exactly one active prototype HTML; no final-v3 / copy variants.
const activePrototypes = tracked.filter(f => /^design\/final\/autotask-ui-.*\.html$/.test(f));
if (activePrototypes.length !== 1 || activePrototypes[0] !== 'design/final/autotask-ui-final-v2.html') {
  failures.push(`prototype must be exactly design/final/autotask-ui-final-v2.html: ${activePrototypes.join(', ') || '(none)'}`);
}

// Only one repo consolidation graph and one UI closeout graph.
const graphs = tracked.filter(f => /^workflow\/.*-tasks\.json$/.test(f));
const allowedGraphs = new Set([
  'workflow/repo-consolidation-tasks.json',
  'workflow/ui-1to1-closeout-tasks.json',
]);
for (const g of graphs) {
  if (!allowedGraphs.has(g)) failures.push(`extra task graph must be archived: ${g}`);
}

// Canonical doc uniqueness: these names must exist only under docs/00-canon.
const canonicalNames = new Set(['BLUEPRINT.md', 'TRUTH.md', 'LEDGER.md', 'PROGRESS.md']);
const canonicalHits = [];
function walk(dir) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (['.git', 'build', '.gradle', '.kotlin', 'node_modules'].includes(entry.name)) continue;
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(full);
    else if (canonicalNames.has(entry.name)) canonicalHits.push(path.relative(root, full));
  }
}
walk(root);
for (const rel of canonicalHits) {
  if (!rel.startsWith(`docs${path.sep}00-canon${path.sep}`)) {
    failures.push(`duplicate canonical doc: ${rel}`);
  }
}

// Hardcoded endpoint warnings (owned by RH-005 config task).
const appJava = path.join(root, 'app/src/main/java');
const hardcoded = [];
if (fs.existsSync(appJava)) {
  const scan = (dir) => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) scan(full);
      else if (entry.name.endsWith('.kt')) {
        const text = fs.readFileSync(full, 'utf8');
        if (/127\.0\.0\.1:11434|signalPort[\s\S]{0,40}8765|DEFAULT_SIGNAL_PORT\s*=\s*8765/.test(text)) {
          hardcoded.push(path.relative(root, full));
        }
      }
    }
  };
  scan(appJava);
}
if (hardcoded.length && !fs.existsSync(path.join(root, 'app/src/main/java/top/xjunz/tasker/core/AppConfig.kt'))) {
  warnings.push(`hardcoded endpoint defaults outside AppConfig: ${[...new Set(hardcoded)].join(', ')}`);
}

console.log(`TRACKED: ${tracked.length}`);
if (warnings.length) {
  console.log('\nWARN:');
  for (const w of warnings) console.log(`  - ${w}`);
}
if (failures.length) {
  console.log('\nFAIL:');
  for (const f of failures) console.log(`  - ${f}`);
  console.log(`\nRESULT: FAIL (${failures.length})`);
  process.exit(1);
}
console.log('\nRESULT: PASS');
