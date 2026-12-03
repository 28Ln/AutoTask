#!/usr/bin/env node
/**
 * Root whitelist gate.
 *
 * The repository root is an entry surface, not a scratch directory.
 * Allowed:
 *   - any top-level name that is tracked by git;
 *   - a fixed set of local-only names that are ignored by .gitignore.
 *
 * Anything else at the root fails. This catches ad-hoc files such as
 * r2-fault.txt that check_repo.js and check_repo_hygiene.js do not see.
 *
 * Usage:
 *   node tools/check_root_whitelist.js
 */
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const root = path.resolve(__dirname, '..');

// Local-only entries that are intentionally not tracked. Keep this list short
// and explicit; adding a new root entry requires changing this list.
const LOCAL_ALLOWED = new Set([
  '.git',
  '.claude',
  '.gradle',
  '.idea',
  '.kotlin',
  'build',
  'debug.keystore',
  'local.properties',
  'skills-lock.json',
]);

function checkRootWhitelist() {
  const tracked = execFileSync('git', ['ls-files'], { cwd: root, encoding: 'utf8' })
    .split(/\r?\n/)
    .filter(Boolean);
  const trackedTop = new Set(tracked.map((rel) => rel.split('/')[0]));
  const entries = fs.readdirSync(root, { withFileTypes: true });
  const extra = [];
  for (const entry of entries) {
    const name = entry.name;
    if (trackedTop.has(name)) continue;
    if (LOCAL_ALLOWED.has(name)) continue;
    extra.push(entry.isDirectory() ? `${name}/` : name);
  }
  return extra.sort();
}

if (require.main === module) {
  const extra = checkRootWhitelist();
  if (extra.length) {
    console.error('ROOT WHITELIST FAILED');
    for (const name of extra) console.error(`  - untracked and not ignored at root: ${name}`);
    process.exit(1);
  }
  console.log('ROOT WHITELIST: PASS');
}

module.exports = { checkRootWhitelist, LOCAL_ALLOWED };
