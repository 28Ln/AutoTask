#!/usr/bin/env node
/**
 * AutoTask task package contract validator.
 *
 * Validates:
 *   - one .xtsk JSON against docs/governance/schemas/xtsk.schema.json
 *   - one .xtsks zip against docs/governance/schemas/xtsks.schema.json (manifest)
 *   - legacy .xtsks without manifest.json (v1) as a warning, not a failure
 *   - checksum (m.s) against the engine's CRC32 algorithm
 *   - manifest file hashes/sizes and task entries against the actual zip
 *
 * Usage:
 *   node tools/governance/validate_xtsk.js [file] [--self-test] [--json]
 *
 * Exit code 0 = no FAIL; 1 = at least one FAIL.
 */
'use strict';

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { readZip, writeZip, taskChecksum } = require('../xtsk.js');

const ROOT = path.resolve(__dirname, '..', '..');
const SCHEMA_DIR = path.join(ROOT, 'docs/governance/schemas');
const DEFAULT_FILE = path.join(ROOT, 'app/src/main/assets/presets.xtsks');
const TMP_DIR = path.join(ROOT, 'build/governance/xtsk-v2-selftest');
const CURRENT_APP_VERSION = 19;
const CURRENT_FORMAT_VERSION = 2;

const schemaCache = new Map();

function loadSchema(file) {
  const abs = path.resolve(file);
  if (!schemaCache.has(abs)) {
    schemaCache.set(abs, JSON.parse(fs.readFileSync(abs, 'utf8')));
  }
  return { doc: schemaCache.get(abs), path: abs };
}

function resolvePointer(doc, pointer) {
  if (!pointer || pointer === '#') return doc;
  const clean = pointer.startsWith('#') ? pointer.slice(1) : pointer;
  return clean
    .split('/')
    .filter(Boolean)
    .map((s) => s.replace(/~1/g, '/').replace(/~0/g, '~'))
    .reduce((node, key) => (node == null ? node : node[key]), doc);
}

function deepEqual(a, b) {
  if (a === b) return true;
  if (typeof a !== typeof b) return false;
  if (a === null || b === null) return false;
  if (Array.isArray(a) || Array.isArray(b)) {
    if (!Array.isArray(a) || !Array.isArray(b) || a.length !== b.length) return false;
    return a.every((v, i) => deepEqual(v, b[i]));
  }
  if (typeof a === 'object') {
    const ka = Object.keys(a).sort();
    const kb = Object.keys(b).sort();
    if (ka.length !== kb.length || ka.some((k, i) => k !== kb[i])) return false;
    return ka.every((k) => deepEqual(a[k], b[k]));
  }
  return false;
}

function pathLabel(base, key, isIndex = false) {
  return isIndex ? `${base}[${key}]` : `${base}.${key}`;
}

function typeMatches(type, data) {
  switch (type) {
    case 'object':
      return data !== null && typeof data === 'object' && !Array.isArray(data);
    case 'array':
      return Array.isArray(data);
    case 'integer':
      return typeof data === 'number' && Number.isInteger(data);
    case 'number':
      return typeof data === 'number' && Number.isFinite(data);
    case 'string':
      return typeof data === 'string';
    case 'boolean':
      return typeof data === 'boolean';
    case 'null':
      return data === null;
    default:
      return true;
  }
}

function validateInner(schema, data, ctx) {
  if (!schema || typeof schema !== 'object') return;

  if (schema.$ref) {
    const ref = schema.$ref;
    const hash = ref.indexOf('#');
    const filePart = hash === -1 ? ref : ref.slice(0, hash);
    const pointer = hash === -1 ? '' : ref.slice(hash);
    let targetDoc = ctx.rootDoc;
    let targetPath = ctx.rootPath;
    if (filePart) {
      const target = loadSchema(path.resolve(path.dirname(ctx.rootPath), filePart));
      targetDoc = target.doc;
      targetPath = target.path;
    }
    const resolved = resolvePointer(targetDoc, pointer);
    if (!resolved) {
      ctx.errors.push(`${ctx.path}: unresolved $ref ${ref}`);
      return;
    }
    validateInner(resolved, data, { ...ctx, rootDoc: targetDoc, rootPath: targetPath });
    return;
  }

  if (Array.isArray(schema.allOf)) {
    for (const sub of schema.allOf) validateInner(sub, data, ctx);
  }

  if (Array.isArray(schema.anyOf)) {
    const oks = schema.anyOf.filter((sub) => collect(sub, data, ctx).length === 0);
    if (oks.length === 0) ctx.errors.push(`${ctx.path}: does not match anyOf`);
  }

  if (Array.isArray(schema.oneOf)) {
    const oks = schema.oneOf.filter((sub) => collect(sub, data, ctx).length === 0);
    if (oks.length !== 1) ctx.errors.push(`${ctx.path}: matches ${oks.length} oneOf branches, expected 1`);
  }

  if (schema.const !== undefined && !deepEqual(schema.const, data)) {
    ctx.errors.push(`${ctx.path}: expected const ${JSON.stringify(schema.const)}`);
  }

  if (Array.isArray(schema.enum) && !schema.enum.some((v) => deepEqual(v, data))) {
    ctx.errors.push(`${ctx.path}: not in enum ${JSON.stringify(schema.enum)}`);
  }

  if (schema.type) {
    const types = Array.isArray(schema.type) ? schema.type : [schema.type];
    if (!types.some((t) => typeMatches(t, data))) {
      ctx.errors.push(`${ctx.path}: expected type ${types.join('|')}, got ${Array.isArray(data) ? 'array' : data === null ? 'null' : typeof data}`);
      return;
    }
  }

  if (typeof data === 'number') {
    if (schema.minimum !== undefined && data < schema.minimum) {
      ctx.errors.push(`${ctx.path}: ${data} < minimum ${schema.minimum}`);
    }
    if (schema.maximum !== undefined && data > schema.maximum) {
      ctx.errors.push(`${ctx.path}: ${data} > maximum ${schema.maximum}`);
    }
  }

  if (typeof data === 'string') {
    if (schema.minLength !== undefined && data.length < schema.minLength) {
      ctx.errors.push(`${ctx.path}: length ${data.length} < minLength ${schema.minLength}`);
    }
    if (schema.maxLength !== undefined && data.length > schema.maxLength) {
      ctx.errors.push(`${ctx.path}: length ${data.length} > maxLength ${schema.maxLength}`);
    }
    if (schema.pattern) {
      let re;
      try {
        re = new RegExp(schema.pattern);
      } catch (e) {
        ctx.errors.push(`${ctx.path}: invalid schema pattern ${schema.pattern}`);
        re = null;
      }
      if (re && !re.test(data)) ctx.errors.push(`${ctx.path}: does not match pattern ${schema.pattern}`);
    }
  }

  if (Array.isArray(data)) {
    if (schema.minItems !== undefined && data.length < schema.minItems) {
      ctx.errors.push(`${ctx.path}: ${data.length} items < minItems ${schema.minItems}`);
    }
    if (schema.maxItems !== undefined && data.length > schema.maxItems) {
      ctx.errors.push(`${ctx.path}: ${data.length} items > maxItems ${schema.maxItems}`);
    }
    if (schema.items) {
      data.forEach((item, i) => validateInner(schema.items, item, { ...ctx, path: pathLabel(ctx.path, i, true) }));
    }
  }

  if (data !== null && typeof data === 'object' && !Array.isArray(data)) {
    if (Array.isArray(schema.required)) {
      for (const key of schema.required) {
        if (!(key in data)) ctx.errors.push(`${ctx.path}: missing required property "${key}"`);
      }
    }
    const props = schema.properties || {};
    for (const [key, value] of Object.entries(data)) {
      if (props[key]) {
        validateInner(props[key], value, { ...ctx, path: pathLabel(ctx.path, key) });
        continue;
      }
      let matched = false;
      if (schema.patternProperties) {
        for (const [pattern, sub] of Object.entries(schema.patternProperties)) {
          if (new RegExp(pattern).test(key)) {
            matched = true;
            validateInner(sub, value, { ...ctx, path: pathLabel(ctx.path, key) });
          }
        }
      }
      if (matched) continue;
      if (schema.additionalProperties === false) {
        ctx.errors.push(`${ctx.path}: additional property "${key}" is not allowed`);
      } else if (schema.additionalProperties && typeof schema.additionalProperties === 'object') {
        validateInner(schema.additionalProperties, value, { ...ctx, path: pathLabel(ctx.path, key) });
      }
    }
  }
}

function collect(schema, data, ctx) {
  const errors = [];
  validateInner(schema, data, { ...ctx, errors });
  return errors;
}

function validateDocument(schemaFile, data) {
  const { doc, path: schemaPath } = loadSchema(schemaFile);
  const errors = [];
  validateInner(doc, data, { rootDoc: doc, rootPath: schemaPath, errors, path: '$' });
  return errors;
}

function sha256(buf) {
  return crypto.createHash('sha256').update(buf).digest('hex');
}

function reportFile(label, errors, warnings, extra, infos = []) {
  if (errors.length) {
    console.log(`[FAIL] ${label}${extra ? ` — ${extra}` : ''}`);
    for (const e of errors.slice(0, 20)) console.log(`       ${e}`);
    if (errors.length > 20) console.log(`       ... and ${errors.length - 20} more`);
    return false;
  }
  console.log(`[PASS] ${label}${extra ? ` — ${extra}` : ''}`);
  for (const w of warnings) console.log(`[WARNING] ${label} — ${w}`);
  for (const i of infos) console.log(`[INFO] ${label} — ${i}`);
  return true;
}

function validateTaskJson(text, label, errors, warnings) {
  let dto;
  try {
    dto = JSON.parse(text);
  } catch (e) {
    errors.push(`${label}: invalid JSON: ${e.message}`);
    return null;
  }
  errors.push(...validateDocument(path.join(SCHEMA_DIR, 'xtsk.schema.json'), dto));
  try {
    const calc = taskChecksum(dto);
    if (calc !== dto.m.s) {
      errors.push(`${label}: checksum mismatch stored=${dto.m.s} calculated=${calc}`);
    }
  } catch (e) {
    errors.push(`${label}: checksum calculation failed: ${e.message}`);
  }
  return dto;
}

function validateSingle(file) {
  const errors = [];
  const warnings = [];
  const text = fs.readFileSync(file, 'utf8');
  const dto = validateTaskJson(text, path.basename(file), errors, warnings);
  if (dto && dto.pkg) {
    if (dto.pkg.format !== 'autotask.xtsk') warnings.push('pkg.format is not autotask.xtsk');
    if (dto.pkg.format_version > CURRENT_FORMAT_VERSION) {
      warnings.push(`pkg.format_version ${dto.pkg.format_version} is newer than validator ${CURRENT_FORMAT_VERSION}`);
    }
    if (dto.pkg.signature && dto.pkg.signature.algorithm !== 'none' && !dto.pkg.signature.value) {
      errors.push('pkg.signature.value is empty while algorithm is not none');
    }
    if (dto.pkg.signature && dto.pkg.signature.algorithm !== 'none') {
      warnings.push('signature slot is filled; cryptographic verification is not implemented yet');
    }
  }
  const ok = reportFile(path.basename(file), errors, warnings, dto ? `1 task, "${dto.m ? dto.m.ti : '?'}"` : '');
  return { ok, tasks: 1, errors, warnings };
}

function validateBundle(file, { quiet = false } = {}) {
  const errors = [];
  const warnings = [];
  const infos = [];
  const entries = readZip(file);
  const byName = new Map(entries.map((e) => [e.name, e]));
  const taskEntries = entries.filter((e) => e.name.endsWith('.xtsk'));
  const manifestEntry = byName.get('manifest.json');
  let manifest = null;

  if (!taskEntries.length) errors.push('bundle has no .xtsk entries');

  if (!manifestEntry) {
    infos.push('no manifest.json; legacy v1 bundle (still importable, no package metadata)');
  } else {
    try {
      manifest = JSON.parse(manifestEntry.content.toString('utf8'));
    } catch (e) {
      errors.push(`manifest.json: invalid JSON: ${e.message}`);
    }
    if (manifest) {
      errors.push(...validateDocument(path.join(SCHEMA_DIR, 'xtsks.schema.json'), manifest));
      if (manifest.format !== 'autotask.xtsks') errors.push('manifest.format must be autotask.xtsks');
      if (manifest.format_version > CURRENT_FORMAT_VERSION) {
        warnings.push(`format_version ${manifest.format_version} is newer than validator ${CURRENT_FORMAT_VERSION}`);
      }
      if (manifest.min_app_version > manifest.target_app_version) {
        errors.push('min_app_version > target_app_version');
      }
      if (manifest.min_app_version > CURRENT_APP_VERSION) {
        warnings.push(`min_app_version ${manifest.min_app_version} > current app ${CURRENT_APP_VERSION}`);
      }
      if (manifest.compatibility && manifest.compatibility.min_engine_version > manifest.compatibility.max_engine_version) {
        errors.push('compatibility.min_engine_version > max_engine_version');
      }
      if (manifest.signature) {
        if (manifest.signature.algorithm !== 'none' && !manifest.signature.value) {
          errors.push('signature.value is empty while algorithm is not none');
        }
        if (manifest.signature.algorithm !== 'none') {
          warnings.push('signature slot is filled; cryptographic verification is not implemented yet');
        }
      }

      const manifestFiles = new Map((manifest.files || []).map((f) => [f.name, f]));
      for (const entry of taskEntries) {
        const meta = manifestFiles.get(entry.name);
        if (!meta) {
          errors.push(`manifest.files missing ${entry.name}`);
          continue;
        }
        const actualHash = sha256(entry.content);
        if (meta.sha256 !== actualHash) errors.push(`${entry.name}: sha256 ${meta.sha256} != ${actualHash}`);
        if (meta.size !== entry.content.length) errors.push(`${entry.name}: size ${meta.size} != ${entry.content.length}`);
      }
      for (const name of manifestFiles.keys()) {
        if (!byName.has(name)) errors.push(`manifest.files lists missing entry ${name}`);
      }

      const manifestTasks = new Map((manifest.tasks || []).map((t) => [t.file, t]));
      for (const entry of taskEntries) {
        const meta = manifestTasks.get(entry.name);
        if (!meta) {
          errors.push(`manifest.tasks missing ${entry.name}`);
          continue;
        }
        const dto = validateTaskJson(entry.content.toString('utf8'), entry.name, errors, warnings);
        if (dto) {
          if (meta.title !== dto.m.ti) errors.push(`${entry.name}: title ${meta.title} != ${dto.m.ti}`);
          if (meta.task_type !== dto.m.ty) errors.push(`${entry.name}: task_type ${meta.task_type} != ${dto.m.ty}`);
          if (meta.checksum !== dto.m.s) errors.push(`${entry.name}: checksum ${meta.checksum} != ${dto.m.s}`);
        }
      }
    }
  }

  if (!manifest) {
    for (const entry of taskEntries) {
      validateTaskJson(entry.content.toString('utf8'), entry.name, errors, warnings);
    }
  }

  const ok = reportFile(path.basename(file), errors, warnings, `${taskEntries.length} task(s), ${manifest ? 'v2 manifest' : 'legacy v1'}`, infos);
  return { ok, tasks: taskEntries.length, errors, warnings, infos };
}

function makeManifest(format, files, tasks) {
  const now = new Date().toISOString();
  return {
    format,
    format_version: 2,
    package_id: format === 'autotask.xtsk' ? 'autotask.presets.binance.single' : 'autotask.presets.binance',
    package_version: '1.0.0',
    min_app_version: 19,
    target_app_version: 19,
    created_at: now,
    author: 'AutoTask',
    source: 'app/src/main/assets/presets.xtsks',
    license: 'internal',
    compatibility: {
      min_engine_version: 19,
      max_engine_version: 19,
      backward_compatible: true,
      notes: 'v1 bundles without manifest.json remain importable; v2 adds manifest, hashes and signature slot.'
    },
    parameters: [],
    permissions: ['android.permission.ACCESSIBILITY_SERVICE'],
    risk: {
      level: 'high',
      requires_confirmation: true,
      notes: '交易模板；未过真机端到端不得接真钱。'
    },
    signature: {
      algorithm: 'none',
      key_id: 'none',
      value: '',
      signed_at: now
    },
    files,
    tasks
  };
}

function buildSelfTestBundle() {
  const source = path.join(ROOT, 'app/src/main/assets/presets.xtsks');
  const entries = readZip(source);
  const tasks = entries.filter((e) => e.name.endsWith('.xtsk'));
  fs.rmSync(TMP_DIR, { recursive: true, force: true });
  fs.mkdirSync(TMP_DIR, { recursive: true });

  const files = [];
  const taskMeta = [];
  const zipEntries = [];
  for (const entry of tasks) {
    const dto = JSON.parse(entry.content.toString('utf8'));
    const target = path.join(TMP_DIR, entry.name);
    fs.writeFileSync(target, entry.content);
    files.push({ name: entry.name, sha256: sha256(entry.content), size: entry.content.length });
    taskMeta.push({
      file: entry.name,
      title: dto.m.ti,
      task_type: dto.m.ty,
      checksum: dto.m.s,
      risk: 'high',
      parameters: []
    });
    zipEntries.push({ name: entry.name, content: entry.content });
  }

  const manifest = makeManifest('autotask.xtsks', files, taskMeta);
  const manifestBuf = Buffer.from(JSON.stringify(manifest, null, 2), 'utf8');
  fs.writeFileSync(path.join(TMP_DIR, 'manifest.json'), manifestBuf);
  zipEntries.unshift({ name: 'manifest.json', content: manifestBuf });
  const out = path.join(TMP_DIR, 'presets-v2.xtsks');
  writeZip(zipEntries, out);
  return out;
}

function buildSelfTestSingle() {
  const source = path.join(ROOT, 'app/src/main/assets/presets.xtsks');
  const entries = readZip(source);
  const entry = entries.find((e) => e.name.endsWith('.xtsk'));
  if (!entry) throw new Error('no .xtsk entry in presets.xtsks');
  const dto = JSON.parse(entry.content.toString('utf8'));
  const file = { name: entry.name, sha256: sha256(entry.content), size: entry.content.length };
  const task = {
    file: entry.name,
    title: dto.m.ti,
    task_type: dto.m.ty,
    checksum: dto.m.s,
    risk: 'high',
    parameters: []
  };
  dto.pkg = makeManifest('autotask.xtsk', [file], [task]);
  const out = path.join(TMP_DIR, 'single-with-pkg.xtsk');
  fs.writeFileSync(out, JSON.stringify(dto, null, 2));
  return out;
}

function main() {
  const args = process.argv.slice(2);
  const selfTest = args.includes('--self-test');
  const jsonOut = args.includes('--json');
  const positional = args.filter((a) => !a.startsWith('--'));
  const target = positional[0] ? path.resolve(positional[0]) : DEFAULT_FILE;

  console.log('=== AutoTask task package contract ===');
  let ok = true;
  let totalTasks = 0;
  let warnings = 0;

  if (!fs.existsSync(target)) {
    console.log(`[FAIL] file not found: ${target}`);
    process.exit(1);
  }

  if (target.endsWith('.xtsk')) {
    const r = validateSingle(target);
    ok = ok && r.ok;
    totalTasks += r.tasks;
    warnings += r.warnings.length;
  } else {
    const r = validateBundle(target);
    ok = ok && r.ok;
    totalTasks += r.tasks;
    warnings += r.warnings.length;
  }

  if (selfTest) {
    const out = buildSelfTestBundle();
    const r = validateBundle(out, { quiet: true });
    ok = ok && r.ok;
    totalTasks += r.tasks;
    warnings += r.warnings.length;
    console.log(`[INFO] self-test bundle: ${path.relative(ROOT, out)}`);

    const single = buildSelfTestSingle();
    const s = validateSingle(single);
    ok = ok && s.ok;
    totalTasks += s.tasks;
    warnings += s.warnings.length;
    console.log(`[INFO] self-test single: ${path.relative(ROOT, single)}`);
  }

  const summary = `SUMMARY: tasks ${totalTasks} / warnings ${warnings} / result ${ok ? 'PASS' : 'FAIL'}`;
  if (jsonOut) {
    console.log(JSON.stringify({ ok, totalTasks, warnings }));
  } else {
    console.log('---');
    console.log(summary);
  }
  process.exit(ok ? 0 : 1);
}

if (require.main === module) main();

module.exports = { validateDocument, validateBundle, validateSingle };
