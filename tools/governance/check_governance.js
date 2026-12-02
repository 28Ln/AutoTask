#!/usr/bin/env node
/**
 * AutoTask governance check.
 *
 * Read-only. Verifies project identity, registries, manifests, uniqueness and
 * version consistency. Exit code 0 = no FAIL; 1 = at least one FAIL.
 *
 * Run:
 *   node tools/governance/check_governance.js
 */
'use strict';

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { execFileSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..', '..');
const results = [];

function abs(rel) {
  return path.join(ROOT, rel);
}

function exists(rel) {
  return fs.existsSync(abs(rel));
}

function read(rel) {
  return fs.readFileSync(abs(rel), 'utf8');
}

function readJson(rel) {
  return JSON.parse(read(rel));
}

function sha256File(rel) {
  return crypto.createHash('sha256').update(fs.readFileSync(abs(rel))).digest('hex');
}

function gitHead() {
  try {
    return execFileSync('git', ['rev-parse', 'HEAD'], { cwd: ROOT, encoding: 'utf8' }).trim();
  } catch {
    return '';
  }
}

function add(status, name, detail) {
  results.push({ status, name, detail });
}

function run(name, fn) {
  try {
    const r = fn();
    if (!r) {
      add('PASS', name, '');
      return;
    }
    if (typeof r === 'string') {
      add('PASS', name, r);
      return;
    }
    add(r.status || 'PASS', name, r.detail || '');
  } catch (err) {
    add('FAIL', name, err.message);
  }
}

function assert(condition, message) {
  if (!condition) throw new Error(message);
}

function listAllFiles(relDir) {
  const out = [];
  const walk = (dir) => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const child = path.join(dir, entry.name);
      if (entry.isDirectory()) {
        if (['.git', 'build', '.gradle', '.idea', '.kotlin', 'node_modules'].includes(entry.name)) continue;
        walk(child);
      } else if (entry.isFile()) {
        out.push(path.relative(ROOT, child).split(path.sep).join('/'));
      }
    }
  };
  walk(abs(relDir));
  return out;
}

// ---------------------------------------------------------------------------
// 1. Project identity
// ---------------------------------------------------------------------------
run('project identity', () => {
  assert(exists('registry/project-manifest.json'), 'missing registry/project-manifest.json');
  const p = readJson('registry/project-manifest.json');
  for (const key of ['project_id', 'project_name', 'project_slug', 'project_type', 'project_version', 'project_status', 'project_owner', 'project_root', 'project_entry', 'governance_version']) {
    assert(p[key] !== undefined && p[key] !== '', `missing ${key}`);
  }
  assert(/^PRJ-[A-Z0-9-]+-\d{3}$/.test(p.project_id), `bad project_id: ${p.project_id}`);
  assert(p.governance_version === '1.0.0', `unexpected governance_version: ${p.governance_version}`);
  assert(exists(p.project_entry), `project_entry does not exist: ${p.project_entry}`);
  for (const rel of Object.values(p.canonical_sources)) {
    if (Array.isArray(rel)) {
      for (const item of rel) assert(exists(item), `canonical source missing: ${item}`);
    } else {
      assert(exists(rel), `canonical source missing: ${rel}`);
    }
  }
  const head = gitHead();
  if (head && p.git && p.git.head && p.git.head !== head) {
    return { status: 'WARNING', detail: `project manifest HEAD ${p.git.head.slice(0, 7)} != git HEAD ${head.slice(0, 7)}; rebuild the registry` };
  }
  return `project_id=${p.project_id}, version=${p.project_version}, head=${(p.git && p.git.head || '').slice(0, 7)}`;
});

// ---------------------------------------------------------------------------
// 2. Canon, prototype, task-graph uniqueness
// ---------------------------------------------------------------------------
run('canonical uniqueness', () => {
  const files = listAllFiles('.');
  const names = ['BLUEPRINT.md', 'TRUTH.md', 'LEDGER.md', 'PROGRESS.md'];
  const found = {};
  for (const name of names) found[name] = files.filter((f) => path.basename(f) === name);
  for (const name of names) {
    assert(found[name].length === 1, `${name}: expected 1, found ${found[name].length} (${found[name].join(', ')})`);
    assert(found[name][0].startsWith('docs/00-canon/'), `${name} outside docs/00-canon: ${found[name][0]}`);
  }
  return names.map((n) => `${n}=1`).join(', ');
});

run('prototype uniqueness', () => {
  const files = listAllFiles('design');
  const prototypes = files.filter((f) => /autotask-ui-final.*\.html$/i.test(f));
  assert(prototypes.length === 1, `expected 1 prototype, found ${prototypes.length}: ${prototypes.join(', ')}`);
  assert(prototypes[0] === 'design/final/autotask-ui-final-v2.html', `unexpected prototype: ${prototypes[0]}`);
  return prototypes[0];
});

run('active task-graph uniqueness', () => {
  const files = fs.readdirSync(abs('workflow')).filter((f) => /-tasks\.json$/.test(f));
  const expected = ['repo-consolidation-tasks.json', 'ui-1to1-closeout-tasks.json'];
  assert(files.length === expected.length, `expected 2 task graphs, found ${files.length}: ${files.join(', ')}`);
  for (const f of expected) assert(files.includes(f), `missing task graph: ${f}`);
  return files.sort().join(', ');
});

// ---------------------------------------------------------------------------
// 3. Registries
// ---------------------------------------------------------------------------
run('agent registry', () => {
  const r = readJson('registry/agent-registry.json');
  assert(r.project_id === 'PRJ-AUTOTASK-001', 'project_id mismatch');
  assert(Array.isArray(r.agents) && r.agents.length >= 1, 'no agents');
  const ids = new Set();
  const roles = new Set();
  for (const a of r.agents) {
    for (const key of ['agent_id', 'agent_name', 'role', 'responsibilities', 'permissions', 'input_schema', 'output_schema', 'invocation_method', 'status']) {
      assert(a[key] !== undefined, `${a.agent_id || '?'} missing ${key}`);
    }
    assert(/^AGT-[A-Z0-9-]+-\d{3}$/.test(a.agent_id), `bad agent_id: ${a.agent_id}`);
    assert(!ids.has(a.agent_id), `duplicate agent_id: ${a.agent_id}`);
    assert(!roles.has(a.role), `duplicate role: ${a.role}`);
    ids.add(a.agent_id);
    roles.add(a.role);
    assert(a.permissions && Array.isArray(a.permissions.write), `${a.agent_id} permissions.write missing`);
  }
  return `${r.agents.length} agents: ${[...roles].join(', ')}`;
});

run('module registry', () => {
  const r = readJson('registry/module-registry.json');
  assert(r.project_id === 'PRJ-AUTOTASK-001', 'project_id mismatch');
  assert(Array.isArray(r.modules) && r.modules.length === 10, `expected 10 modules, found ${r.modules ? r.modules.length : 0}`);
  const ids = new Set();
  const names = new Set();
  for (const m of r.modules) {
    assert(/^MOD-[A-Z0-9-]+-\d{3}$/.test(m.module_id), `bad module_id: ${m.module_id}`);
    assert(!ids.has(m.module_id), `duplicate module_id: ${m.module_id}`);
    assert(!names.has(m.name), `duplicate module name: ${m.name}`);
    assert(exists(m.path), `module path missing: ${m.path}`);
    ids.add(m.module_id);
    names.add(m.name);
  }
  return r.modules.map((m) => m.name).join(', ');
});

run('component registry', () => {
  const r = readJson('registry/component-registry.json');
  assert(Array.isArray(r.components) && r.components.length >= 1, 'no components');
  const ids = new Set();
  for (const c of r.components) {
    assert(/^CMP-[A-Z0-9-]+-\d{3}$/.test(c.component_id), `bad component_id: ${c.component_id}`);
    assert(!ids.has(c.component_id), `duplicate component_id: ${c.component_id}`);
    ids.add(c.component_id);
    assert(exists(c.code_path), `component code missing: ${c.code_path}`);
    assert(['PASS', 'PARTIAL', 'FAIL', 'BLOCKED', 'NOT_APPLICABLE'].includes(c.acceptance_status), `bad component status: ${c.acceptance_status}`);
  }
  return `${r.components.length} components`;
});

run('api registry', () => {
  const r = readJson('registry/api-registry.json');
  assert(Array.isArray(r.apis) && r.apis.length >= 1, 'no APIs');
  const ids = new Set();
  for (const a of r.apis) {
    assert(/^API-[A-Z0-9-]+-\d{3}$/.test(a.api_id), `bad api_id: ${a.api_id}`);
    assert(!ids.has(a.api_id), `duplicate api_id: ${a.api_id}`);
    ids.add(a.api_id);
    assert(a.method && a.path, `${a.api_id} missing method/path`);
    const m = String(a.implementation || '').match(/^([^:]+\.kt)/);
    assert(m, `${a.api_id} implementation path missing`);
    assert(exists(m[1]), `${a.api_id} implementation missing: ${m[1]}`);
    assert(['PASS', 'PARTIAL', 'FAIL', 'BLOCKED', 'NOT_APPLICABLE'].includes(a.contract_status), `bad contract status: ${a.contract_status}`);
  }
  return `${r.apis.length} APIs: ${r.apis.map((a) => `${a.method} ${a.path}`).join(', ')}`;
});

// ---------------------------------------------------------------------------
// 4. Prototype manifest
// ---------------------------------------------------------------------------
const expectedRoutes = ['home', 'tasks', 'templates', 'tools', 'detail', 'editor', 'inbox', 'logs', 'run', 'settings', 'permissions', 'signal', 'llm', 'system'];

run('prototype manifest', () => {
  const m = readJson('manifests/prototype-manifest.json');
  assert(m.project_id === 'PRJ-AUTOTASK-001', 'project_id mismatch');
  assert(exists(m.prototype_source), `prototype missing: ${m.prototype_source}`);
  assert(Array.isArray(m.pages) && m.pages.length === 14, `expected 14 pages, found ${m.pages ? m.pages.length : 0}`);
  const ids = new Set();
  const routes = [];
  const html = read(m.prototype_source);
  for (const p of m.pages) {
    assert(/^UI-[A-Z0-9-]+-\d{3}$/.test(p.ui_page_id), `bad ui_page_id: ${p.ui_page_id}`);
    assert(!ids.has(p.ui_page_id), `duplicate ui_page_id: ${p.ui_page_id}`);
    ids.add(p.ui_page_id);
    routes.push(p.route);
    assert(expectedRoutes.includes(p.route), `unknown route: ${p.route}`);
    assert(html.includes(`id="${p.route}"`), `prototype section missing: #${p.route}`);
    assert(['DRAFT', 'REVIEW', 'APPROVED', 'RELEASED', 'DEPRECATED'].includes(p.prototype_status), `bad prototype_status: ${p.prototype_status}`);
    assert(Array.isArray(p.screenshots) && p.screenshots.length >= 1, `${p.ui_page_id} has no screenshot`);
    for (const s of p.screenshots) assert(exists(s), `screenshot missing: ${s}`);
  }
  for (const route of expectedRoutes) assert(routes.includes(route), `missing route in manifest: ${route}`);
  return `14 pages, ${routes.length} routes, source=${m.prototype_source}`;
});

// ---------------------------------------------------------------------------
// 5. Asset manifest
// ---------------------------------------------------------------------------
run('asset manifest', () => {
  const m = readJson('manifests/asset-manifest.json');
  assert(Array.isArray(m.assets) && m.assets.length >= 10, `expected >=10 assets, found ${m.assets ? m.assets.length : 0}`);
  const ids = new Set();
  let fileCount = 0;
  for (const a of m.assets) {
    assert(/^AST-[A-Z0-9-]+-\d{3}$/.test(a.asset_id), `bad asset_id: ${a.asset_id}`);
    assert(!ids.has(a.asset_id), `duplicate asset_id: ${a.asset_id}`);
    ids.add(a.asset_id);
    assert(['active', 'deprecated', 'missing', 'not_applicable'].includes(a.status), `bad asset status: ${a.status}`);
    if (a.source_path) {
      assert(exists(a.source_path), `asset missing: ${a.source_path}`);
      const isDir = fs.statSync(abs(a.source_path)).isDirectory();
      if (!isDir && a.file_hash) {
        const actual = sha256File(a.source_path);
        assert(actual === a.file_hash, `hash mismatch: ${a.source_path}`);
        fileCount += 1;
      } else if (!isDir) {
        fileCount += 1;
      }
    }
    if (Array.isArray(a.files)) {
      for (const f of a.files) {
        assert(exists(f.path), `bundle file missing: ${f.path}`);
        assert(sha256File(f.path) === f.sha256, `bundle hash mismatch: ${f.path}`);
        fileCount += 1;
      }
    }
  }
  return `${m.assets.length} assets, ${fileCount} verified files`;
});

// ---------------------------------------------------------------------------
// 6. Design-to-code map + tokens pointer
// ---------------------------------------------------------------------------
run('design-to-code map', () => {
  const map = readJson('manifests/design-to-code-map.json');
  const proto = readJson('manifests/prototype-manifest.json');
  assert(Array.isArray(map.pages) && map.pages.length === 14, `expected 14 pages, found ${map.pages ? map.pages.length : 0}`);
  const protoIds = new Set(proto.pages.map((p) => p.ui_page_id));
  const html = read(proto.prototype_source);
  const ids = new Set();
  for (const p of map.pages) {
    assert(protoIds.has(p.ui_page_id), `page not in prototype manifest: ${p.ui_page_id}`);
    assert(!ids.has(p.ui_page_id), `duplicate page: ${p.ui_page_id}`);
    ids.add(p.ui_page_id);
    assert(html.includes(`id="${p.prototype_section.replace('#', '')}"`), `prototype section missing: ${p.prototype_section}`);
    assert(Array.isArray(p.android_files) && p.android_files.length >= 1, `${p.ui_page_id} has no android file`);
    for (const f of p.android_files) assert(exists(f), `android file missing: ${f}`);
    for (const t of p.tests || []) assert(exists(t), `test missing: ${t}`);
    assert(['PASS', 'PARTIAL', 'FAIL', 'BLOCKED', 'NOT_APPLICABLE'].includes(p.acceptance_status), `bad acceptance status: ${p.acceptance_status}`);
    assert(typeof p.one_to_one_score === 'number' && p.one_to_one_score >= 0 && p.one_to_one_score <= 100, `bad 1:1 score: ${p.one_to_one_score}`);
  }
  return `14 pages mapped; ${map.pages.reduce((n, p) => n + p.android_files.length, 0)} code files`;
});

run('design tokens pointer', () => {
  const m = readJson('manifests/design-tokens.json');
  assert(exists(m.authoritative_source), `token source missing: ${m.authoritative_source}`);
  assert(sha256File(m.authoritative_source) === m.sha256, 'token hash mismatch; update manifests/design-tokens.json');
  const t = JSON.parse(read(m.authoritative_source));
  assert(Object.keys(t.color.dark).length === m.counts.color_dark, 'dark color count mismatch');
  assert(Object.keys(t.color.light).length === m.counts.color_light, 'light color count mismatch');
  assert(Object.keys(t.typography.scale).length === m.counts.typography_levels, 'typography count mismatch');
  assert(Object.keys(t.space).length === m.counts.space_keys, 'space count mismatch');
  assert(Object.keys(t.radius).length === m.counts.radius_keys, 'radius count mismatch');
  assert(Object.keys(t.motion).length === m.counts.motion_tokens, 'motion count mismatch');
  return `${m.counts.color_dark}/${m.counts.color_light} colors, ${m.counts.typography_levels} type levels, ${m.counts.motion_tokens} motion tokens`;
});

// ---------------------------------------------------------------------------
// 7. Task registry + dependency sanity
// ---------------------------------------------------------------------------
run('task registry', () => {
  const r = readJson('registry/task-registry.json');
  const head = gitHead();
  const headMismatch = r.source_head && r.source_head !== head;
  assert(Array.isArray(r.tasks) && r.tasks.length >= 1, 'no tasks');
  const ids = new Set();
  for (const t of r.tasks) {
    assert(!ids.has(t.task_id), `duplicate task_id: ${t.task_id}`);
    ids.add(t.task_id);
    assert(['todo', 'doing', 'done', 'blocked'].includes(t.status), `bad task status: ${t.task_id}=${t.status}`);
  }
  // Compare counts with the two source graphs.
  for (const src of r.source_graphs) {
    const data = JSON.parse(read(src));
    const list = data.tasks || [];
    const expected = { total: list.length, done: list.filter((t) => t.status === 'done').length, doing: list.filter((t) => t.status === 'doing').length, todo: list.filter((t) => t.status === 'todo').length, blocked: list.filter((t) => t.status === 'blocked').length };
    const g = r.graphs.find((x) => x.source === src);
    assert(g, `graph missing: ${src}`);
    for (const k of Object.keys(expected)) assert(g[k] === expected[k], `${src} ${k}: ${g[k]} != ${expected[k]}`);
    // Dependency existence + cycle check within one graph.
    const byId = new Map(list.map((t) => [t.id, t]));
    const state = new Map();
    const visit = (id, stack) => {
      if (state.get(id) === 'done') return;
      if (state.get(id) === 'visiting') throw new Error(`dependency cycle: ${[...stack, id].join(' -> ')}`);
      state.set(id, 'visiting');
      const t = byId.get(id);
      for (const dep of (t && t.depends_on) || []) {
        assert(byId.has(dep), `${src} ${id} depends on missing ${dep}`);
        visit(dep, [...stack, id]);
      }
      state.set(id, 'done');
    };
    for (const t of list) visit(t.id, []);
  }
  if (headMismatch) {
    return { status: 'WARNING', detail: `${r.summary.total} tasks; snapshot generated at ${String(r.source_head).slice(0, 7)}, current HEAD ${head.slice(0, 7)}; rerun build_registry.js after commit` };
  }
  return `${r.summary.total} tasks (done ${r.summary.done}, doing ${r.summary.doing}, todo ${r.summary.todo}, blocked ${r.summary.blocked})`;
});

// ---------------------------------------------------------------------------
// 8. Governance docs + entry pointers + CI
// ---------------------------------------------------------------------------
run('task package contract', () => {
  const schemas = [
    'docs/governance/schemas/task-package.schema.json',
    'docs/governance/schemas/xtsk.schema.json',
    'docs/governance/schemas/xtsks.schema.json',
    'docs/governance/schemas/README.md',
  ];
  for (const f of schemas) assert(exists(f), `missing ${f}`);
  let out;
  try {
    out = execFileSync(process.execPath, ['tools/governance/validate_xtsk.js', 'app/src/main/assets/presets.xtsks', '--self-test'], { cwd: ROOT, encoding: 'utf8' });
  } catch (e) {
    throw new Error(`validate_xtsk failed:\n${(e.stdout || '') + (e.stderr || '')}`);
  }
  const summary = out.split(/\r?\n/).find((line) => line.startsWith('SUMMARY:')) || 'SUMMARY: PASS';
  return `${schemas.length} schema/doc files; ${summary.replace(/^SUMMARY:\s*/, '')}`;
});

run('signal contract', () => {
  const schemaPath = 'docs/governance/schemas/signal.schema.json';
  assert(exists(schemaPath), `missing ${schemaPath}`);
  const schema = JSON.parse(read(schemaPath));
  assert(Array.isArray(schema['x-endpoints']) && schema['x-endpoints'].length === 3, 'signal.schema.json must declare 3 endpoints');
  const contract = 'app/src/main/java/top/xjunz/tasker/task/signal/SignalContract.kt';
  const test = 'app/src/test/kotlin/top/xjunz/tasker/task/signal/SignalContractTest.kt';
  assert(exists(contract), `missing ${contract}`);
  assert(exists(test), `missing ${test}`);
  const hub = read('app/src/main/java/top/xjunz/tasker/task/signal/SignalHub.kt');
  const uses = (hub.match(/SignalContract\./g) || []).length;
  assert(uses >= 5, `SignalHub does not use SignalContract builders (${uses})`);
  return `3 endpoints; contract + test present; SignalHub uses ${uses} builders`;
});

run('agent invocation log', () => {
  const doc = 'docs/governance/AGENT-INVOCATION.md';
  const log = 'registry/invocation-log.jsonl';
  assert(exists(doc), `missing ${doc}`);
  assert(exists(log), `missing ${log}`);
  const lines = read(log).split(/\r?\n/).filter((line) => line.trim().length > 0);
  assert(lines.length >= 2, `invocation log needs at least 2 records, got ${lines.length}`);
  const requestIds = new Set();
  const statuses = new Set(['requested', 'running', 'succeeded', 'failed', 'blocked', 'cancelled']);
  for (let i = 0; i < lines.length; i += 1) {
    let r;
    try {
      r = JSON.parse(lines[i]);
    } catch (e) {
      throw new Error(`invocation log line ${i + 1} is not JSON: ${e.message}`);
    }
    for (const k of ['schema_version', 'request_id', 'task_id', 'caller', 'target', 'status', 'started_at', 'finished_at', 'artifacts', 'evidence']) {
      assert(r[k] !== undefined, `invocation line ${i + 1} missing ${k}`);
    }
    assert(!requestIds.has(r.request_id), `duplicate request_id: ${r.request_id}`);
    requestIds.add(r.request_id);
    assert(statuses.has(r.status), `bad invocation status: ${r.status}`);
    assert(Array.isArray(r.artifacts) && r.artifacts.length > 0, `invocation ${r.request_id} needs artifacts`);
    assert(Array.isArray(r.evidence) && r.evidence.length > 0, `invocation ${r.request_id} needs evidence`);
    for (const artifact of r.artifacts) assert(exists(artifact), `invocation ${r.request_id} artifact missing: ${artifact}`);
    assert(!Number.isNaN(Date.parse(r.started_at)), `bad started_at: ${r.started_at}`);
    assert(!Number.isNaN(Date.parse(r.finished_at)), `bad finished_at: ${r.finished_at}`);
  }
  return `${lines.length} records; ${requestIds.size} unique request_id`;
});

run('compatibility matrix', () => {
  const file = 'docs/governance/COMPATIBILITY.md';
  assert(exists(file), `missing ${file}`);
  const text = read(file);
  for (const token of ['v1', 'v2', 'min_app_version', 'manifest.json', '回滚', '2.1.0-fusion']) {
    assert(text.includes(token), `COMPATIBILITY.md missing ${token}`);
  }
  return 'v1/v2 × App 2.1.0-fusion; v2 manifest read gap recorded';
});

run('evidence contract', () => {
  const doc = 'docs/governance/EVIDENCE-CONTRACT.md';
  const schemaFile = 'docs/governance/schemas/evidence.schema.json';
  const sampleFile = 'docs/governance/examples/evidence-sample.json';
  for (const f of [doc, schemaFile, sampleFile]) assert(exists(f), `missing ${f}`);
  const schema = JSON.parse(read(schemaFile));
  const sample = JSON.parse(read(sampleFile));
  for (const k of schema.required || []) assert(sample[k] !== undefined, `evidence sample missing ${k}`);
  assert(/^RUN-[0-9]{8}-[0-9]{6}-[A-Z0-9]{4}$/.test(sample.run_id), `bad run_id: ${sample.run_id}`);
  assert(/^TRC-[a-f0-9]{16}$/.test(sample.trace_id), `bad trace_id: ${sample.trace_id}`);
  assert(sample.run_id !== sample.trace_id, 'run_id and trace_id must differ');
  assert(sample.signal_id === null || /^[A-Za-z0-9][A-Za-z0-9._:-]+$/.test(sample.signal_id), `bad signal_id: ${sample.signal_id}`);
  const registry = JSON.parse(read('registry/task-registry.json'));
  const taskIds = new Set((registry.tasks || []).map((t) => t.task_id));
  assert(taskIds.has(sample.task_id), `evidence task_id not in registry: ${sample.task_id}`);
  for (const artifact of sample.artifacts) assert(exists(artifact), `evidence artifact missing: ${artifact}`);
  return `4-tuple sample valid; task_id ${sample.task_id} resolvable`;
});

run('governance docs present', () => {
  const files = ['docs/governance/README.md', 'docs/governance/AUDIT-REPORT.md', 'docs/governance/GAP-ANALYSIS.md', 'docs/governance/IMPLEMENTATION-PLAN.md'];
  for (const f of files) assert(exists(f), `missing ${f}`);
  return files.join(', ');
});

run('entry pointers', () => {
  const agents = read('AGENTS.md');
  assert(agents.includes('docs/governance/README.md'), 'AGENTS.md does not point to docs/governance/README.md');
  const index = read('docs/00-canon/INDEX.md');
  assert(index.includes('docs/governance/README.md'), 'docs/00-canon/INDEX.md does not point to docs/governance/README.md');
  return 'AGENTS.md + canon INDEX point to governance index';
});

run('CI governance gate', () => {
  const ci = read('.github/workflows/android.yml');
  assert(ci.includes('node tools/governance/check_governance.js'), 'CI does not run governance check');
  return 'governance check is in Android CI';
});

// ---------------------------------------------------------------------------
// 9. Security: tracked secrets
// ---------------------------------------------------------------------------
run('tracked secrets', () => {
  let tracked = '';
  try {
    tracked = execFileSync('git', ['ls-files'], { cwd: ROOT, encoding: 'utf8' });
  } catch {
    return { status: 'WARNING', detail: 'git ls-files unavailable' };
  }
  const bad = tracked.split(/\r?\n/).filter((f) => {
    if (!f) return false;
    if (f === 'local.properties' || f.endsWith('.keystore') || f.endsWith('.jks') || f.endsWith('.env')) return true;
    if (/(^|\/)\.env(\.|$)/.test(f)) return true;
    return false;
  });
  assert(bad.length === 0, `tracked secret-like files: ${bad.join(', ')}`);
  return 'no tracked local.properties / keystore / .env / .jks';
});

// ---------------------------------------------------------------------------
// 10. Known documentation drift (WARNING, not a hard gate)
// ---------------------------------------------------------------------------
run('document drift scan', () => {
  const warnings = [];
  if (exists('.github/workflows/android.yml')) {
    const ledger = read('docs/00-canon/LEDGER.md');
    if (ledger.includes('无 CI') || ledger.includes('仓库无 `.github`')) warnings.push('LEDGER D22 still says no CI');
  }
  const matrix = read('design/final/UI_STATE_MATRIX.md');
  if (matrix.includes('v1 保留为基线')) warnings.push('UI_STATE_MATRIX still says v1 is retained');
  const release = read('docs/RELEASE.md');
  const bundle = 'docs/exports/autotask-delivery-2026-12-01.bundle';
  if (release.includes(bundle) && !exists(bundle)) warnings.push('RELEASE.md references a missing bundle');
  const demo = read('docs/DEMO.md');
  if (demo.includes('UPTIME')) warnings.push('DEMO.md lists UPTIME but livebar has 4 segments');
  const iconMap = read('design/final/ICON_MAP.md');
  if (iconMap.split(/\r?\n/).filter((l) => l.trim().startsWith('|')).length < 10 && !iconMap.includes('39/41')) warnings.push('ICON_MAP has fewer than 10 table rows and no explicit partial-scope note');
  const index = read('docs/00-canon/INDEX.md');
  if (index.includes('319d5de') && !index.includes('879fef9')) warnings.push('canon INDEX current stage still anchors 319d5de');
  if (warnings.length) return { status: 'WARNING', detail: warnings.join('; ') };
  return 'no known drift';
});

// ---------------------------------------------------------------------------
// Summary
// ---------------------------------------------------------------------------
const order = { PASS: 0, WARNING: 1, FAIL: 2, BLOCKED: 3 };
const counts = { PASS: 0, WARNING: 0, FAIL: 0, BLOCKED: 0 };
for (const r of results) counts[r.status] = (counts[r.status] || 0) + 1;

console.log('=== AutoTask governance check ===');
for (const r of results) {
  console.log(`[${r.status}] ${r.name}${r.detail ? ` — ${r.detail}` : ''}`);
}
console.log('---');
console.log(`SUMMARY: PASS ${counts.PASS} / WARNING ${counts.WARNING} / FAIL ${counts.FAIL} / BLOCKED ${counts.BLOCKED}`);

const failed = results.filter((r) => r.status === 'FAIL' || r.status === 'BLOCKED');
if (failed.length) {
  console.log('RESULT: FAIL');
  process.exit(1);
}
console.log('RESULT: PASS');
