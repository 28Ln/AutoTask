#!/usr/bin/env node
/*
 * set-task-status.js - update a task's status in workflow/ui-platform-v2-tasks.json.
 * Usage: node tools/audit/set-task-status.js AT-UI-018 done|doing|blocked|todo
 * Only touches status; keeps everything else byte-identical (2-space JSON).
 */
const fs = require('fs');
const path = require('path');
const repo = path.resolve(__dirname, '..', '..');
const file = path.join(repo, 'workflow/ui-platform-v2-tasks.json');

const [, , id, status] = process.argv;
if (!id || !status) { console.error('usage: set-task-status.js <id> <status>'); process.exit(2); }
const allowed = ['done', 'doing', 'blocked', 'todo'];
if (!allowed.includes(status)) { console.error('bad status ' + status); process.exit(2); }

const data = JSON.parse(fs.readFileSync(file, 'utf8'));
const task = (data.tasks || []).find(t => t.id === id);
if (!task) { console.error('no such task ' + id); process.exit(2); }
const prev = task.status;
task.status = status;
fs.writeFileSync(file, JSON.stringify(data, null, 2) + '\n', 'utf8');
console.log(`${id}: ${prev} -> ${status}`);