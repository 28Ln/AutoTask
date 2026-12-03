#!/usr/bin/env node
/**
 * AutoTask governance registry builder.
 *
 * Generates:
 * - manifests/asset-manifest.json
 * - registry/task-registry.json
 *
 * It never edits the authoritative sources. Run:
 *   node tools/governance/build_registry.js
 */
'use strict';

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const ROOT = path.resolve(__dirname, '..', '..');

function abs(rel) {
  return path.join(ROOT, rel);
}

function posix(rel) {
  return rel.split(path.sep).join('/');
}

function sha256(buf) {
  return crypto.createHash('sha256').update(buf).digest('hex');
}

function fileEntry(rel) {
  const full = abs(rel);
  const buf = fs.readFileSync(full);
  const ext = path.extname(rel).toLowerCase();
  let dimensions = null;
  if (ext === '.png' && buf.length >= 24) {
    const signature = buf.subarray(0, 8).toString('hex');
    if (signature === '89504e470d0a1a0a') {
      dimensions = { width: buf.readUInt32BE(16), height: buf.readUInt32BE(20) };
    }
  }
  return {
    path: posix(rel),
    bytes: buf.length,
    format: ext.replace('.', '') || 'unknown',
    dimensions,
    sha256: sha256(buf)
  };
}

function listFiles(relDir, filter) {
  const full = abs(relDir);
  const out = [];
  const walk = (dir) => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true }).sort((a, b) => a.name.localeCompare(b.name))) {
      const child = path.join(dir, entry.name);
      if (entry.isDirectory()) {
        walk(child);
      } else if (entry.isFile() && (!filter || filter(entry.name))) {
        out.push(fileEntry(path.relative(ROOT, child)));
      }
    }
  };
  walk(full);
  return out;
}

function bundleEntry(relDir, filter) {
  const files = listFiles(relDir, filter);
  const totalBytes = files.reduce((sum, f) => sum + f.bytes, 0);
  const bundleHash = sha256(Buffer.from(files.map((f) => f.sha256).join('\n')));
  return { files, totalBytes, bundleHash };
}


function buildAssetManifest() {
  const starter = bundleEntry('design/final/android/res');
  const previews = bundleEntry('design/final/previews', (name) => name.endsWith('.png'));

  const single = (id, type, rel, usagePages, license, note) => {
    const f = fileEntry(rel);
    return {
      asset_id: id,
      asset_type: type,
      filename: path.basename(rel),
      source_path: f.path,
      file_hash: f.sha256,
      bytes: f.bytes,
      format: f.format,
      dimensions: f.dimensions,
      version: '1.0.0',
      source: 'AutoTask design baseline',
      license: license || 'project-internal',
      usage_pages: usagePages,
      usage_components: [],
      status: 'active',
      note: note || ''
    };
  };

  const assets = [
    single('AST-AUTOTASK-PROTOTYPE-001', 'prototype', 'design/final/autotask-ui-final-v2.html', ['all'], 'project-internal', 'Single approved prototype; no second HTML.'),
    single('AST-AUTOTASK-TOKENS-001', 'tokens', 'design/final/tokens.json', ['all'], 'project-internal', 'Authoritative token source.'),
    single('AST-AUTOTASK-SPEC-001', 'spec', 'design/final/UI_SPEC.md', ['all'], 'project-internal', 'IA, page specs, Android mapping.'),
    single('AST-AUTOTASK-SPEC-002', 'spec', 'design/final/UI_STATE_MATRIX.md', ['all'], 'project-internal', '14x6 state coverage matrix.'),
    single('AST-AUTOTASK-SPEC-003', 'spec', 'design/final/ANDROID_1TO1_COMPOSITION.md', ['all'], 'project-internal', '390dp composition contract.'),
    single('AST-AUTOTASK-SPEC-004', 'spec', 'design/final/PROTOTYPE_INDEX.md', ['all'], 'project-internal', 'Page URLs and screenshot reproduction.'),
    single('AST-AUTOTASK-SPEC-005', 'spec', 'design/final/ICON_MAP.md', ['all'], 'project-internal', '39/39 icon usage map; 4 bottom-nav icons byte-checked.'),
    single('AST-AUTOTASK-SPEC-006', 'spec', 'design/final/DESIGN-CHANGELOG.md', ['all'], 'project-internal', 'Design source and state-matrix changelog v2.0-v2.2.'),
    {
      asset_id: 'AST-AUTOTASK-STARTER-001',
      asset_type: 'starter-bundle',
      filename: 'design/final/android/res',
      source_path: 'design/final/android/res',
      file_hash: starter.bundleHash,
      bytes: starter.totalBytes,
      format: 'xml-bundle',
      dimensions: null,
      version: '1.0.0',
      source: 'AutoTask design baseline',
      license: 'project-internal',
      usage_pages: ['all'],
      usage_components: ['CMP-AUTOTASK-LIVEBAR-001', 'CMP-AUTOTASK-BOTTOMNAV-001'],
      status: 'active',
      files: starter.files,
      note: '19 starter files; 14 byte-identical with app, 5 differ.'
    },
    {
      asset_id: 'AST-AUTOTASK-PREVIEW-001',
      asset_type: 'preview-bundle',
      filename: 'design/final/previews',
      source_path: 'design/final/previews',
      file_hash: previews.bundleHash,
      bytes: previews.totalBytes,
      format: 'png-bundle',
      dimensions: null,
      version: '1.0.0',
      source: 'AutoTask design baseline',
      license: 'project-internal',
      usage_pages: ['all'],
      usage_components: [],
      status: 'active',
      files: previews.files,
      note: '28 static previews: 14 pages x light/dark.'
    }
  ];

  const iconNames = [
    ['AST-AUTOTASK-ICON-001', 'ic_autotask_bell.xml'],
    ['AST-AUTOTASK-ICON-002', 'ic_autotask_home.xml'],
    ['AST-AUTOTASK-ICON-003', 'ic_autotask_plus.xml'],
    ['AST-AUTOTASK-ICON-004', 'ic_autotask_tasks.xml'],
    ['AST-AUTOTASK-ICON-005', 'ic_autotask_templates.xml'],
    ['AST-AUTOTASK-ICON-006', 'ic_autotask_tools.xml']
  ];
  for (const [id, name] of iconNames) {
    assets.push(single(id, 'icon', `design/final/android/res/drawable/${name}`, ['home', 'tasks', 'templates', 'tools', 'system'], 'project-internal', 'Design starter icon.'));
  }
  assets.push(single('AST-AUTOTASK-APPICON-001', 'app-icon', 'app/src/main/res/drawable/ic_autotask_theme.xml', ['home', 'settings', 'system'], 'project-internal', 'App-only theme icon; not present in design starter.'));

  assets.push({
    asset_id: 'AST-AUTOTASK-FONT-001',
    asset_type: 'font',
    filename: null,
    source_path: null,
    file_hash: null,
    bytes: 0,
    format: 'none',
    dimensions: null,
    version: '1.0.0',
    source: 'system font',
    license: 'n/a',
    usage_pages: ['all'],
    usage_components: [],
    status: 'not_applicable',
    note: 'No @font-face and no bundled font; Android uses the system font.'
  });

  const manifest = {
    schema_version: '1.0.0',
    project_id: 'PRJ-AUTOTASK-001',
    generated_by: 'tools/governance/build_registry.js',
    generated_at: new Date().toISOString(),
    source_root: 'design/final',
    assets
  };
  fs.writeFileSync(abs('manifests/asset-manifest.json'), JSON.stringify(manifest, null, 2) + '\n', 'utf8');
  return { count: assets.length, files: assets.reduce((n, a) => n + (a.files ? a.files.length : a.source_path ? 1 : 0), 0) };
}

function buildTaskRegistry() {
  const sources = [
    'workflow/repo-consolidation-tasks.json',
    'workflow/ui-1to1-closeout-tasks.json'
  ];
  const graphs = [];
  const tasks = [];
  for (const rel of sources) {
    const data = JSON.parse(fs.readFileSync(abs(rel), 'utf8'));
    const list = Array.isArray(data.tasks) ? data.tasks : [];
    const summary = {
      source: rel,
      meta: data.meta || {},
      total: list.length,
      done: list.filter((t) => t.status === 'done').length,
      doing: list.filter((t) => t.status === 'doing').length,
      todo: list.filter((t) => t.status === 'todo').length,
      blocked: list.filter((t) => t.status === 'blocked').length
    };
    graphs.push(summary);
    for (const t of list) {
      tasks.push({
        task_id: t.id,
        graph: rel,
        phase: t.phase || null,
        gate: t.gate || null,
        status: t.status,
        owner: t.owner || null,
        title: t.title || '',
        priority: t.priority || null,
        depends_on: Array.isArray(t.depends_on) ? t.depends_on : [],
        evidence_count: Array.isArray(t.evidence) ? t.evidence.length : 0
      });
    }
  }
  const registry = {
    schema_version: '1.0.0',
    project_id: 'PRJ-AUTOTASK-001',
    generated_by: 'tools/governance/build_registry.js',
    generated_at: new Date().toISOString(),
    source_head: null,
    source_head_policy: 'volatile; read `git log -1`; registry content is generated from the two active task graphs',
    source_graphs: sources,
    summary: {
      total: tasks.length,
      done: tasks.filter((t) => t.status === 'done').length,
      doing: tasks.filter((t) => t.status === 'doing').length,
      todo: tasks.filter((t) => t.status === 'todo').length,
      blocked: tasks.filter((t) => t.status === 'blocked').length
    },
    graphs,
    tasks
  };
  fs.writeFileSync(abs('registry/task-registry.json'), JSON.stringify(registry, null, 2) + '\n', 'utf8');
  return registry.summary;
}

function main() {
  const asset = buildAssetManifest();
  const task = buildTaskRegistry();
  console.log(`ASSET MANIFEST: ${asset.count} assets, ${asset.files} files`);
  console.log(`TASK REGISTRY: ${task.total} tasks (done ${task.done}, doing ${task.doing}, todo ${task.todo}, blocked ${task.blocked})`);
  console.log('OK');
}

main();
