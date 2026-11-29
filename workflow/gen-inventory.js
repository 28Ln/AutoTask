#!/usr/bin/env node
/*
 * gen-inventory.js — 生成功能清单 docs/audit/inventory.csv
 * 扫描 AndroidManifest 组件 + 平台路由 + 设置项 + 权限 + 网络/存储入口，
 * 标注 模块 / 入口(file:line) / UI_SPEC 章节 / 任务ID。静态扫描(E1)。
 * 任务ID 从 workflow/ui-platform-v2-tasks.json 的 owns 反查（简化：路由→任务手映射）。
 */
const fs = require('fs');
const path = require('path');

const repo = path.resolve(__dirname, '..');
const auditDir = path.join(repo, 'docs', 'audit');
fs.mkdirSync(auditDir, { recursive: true });

function readLines(rel) {
  const p = path.join(repo, rel);
  if (!fs.existsSync(p)) return [];
  return fs.readFileSync(p, 'utf8').split(/\r?\n/);
}
function findLine(lines, re) {
  for (let i = 0; i < lines.length; i++) { if (re.test(lines[i])) return i + 1; }
  return 0;
}

const rows = [];
const push = (mod, kind, entry, spec, task, note='') => rows.push({ module: mod, kind, entry, ui_spec: spec, task_id: task, note });

// --- Manifest 组件 ---
const man = readLines('app/src/main/AndroidManifest.xml');
const manRel = 'app/src/main/AndroidManifest.xml';
const grab = (re, kind, task, spec) => {
  man.forEach((ln, i) => {
    const m = ln.match(re);
    if (m) push('app', kind, `${manRel}:${i+1} (${m[1]})`, spec, task);
  });
};
grab(/android:name="([^"]*Activity[^"]*)"/, 'Activity', 'AT-UI-003', '§3.1');
grab(/android:name="([^"]*Service[^"]*)"/, 'Service', 'AT-UI-009', '§6');
grab(/android:name="([^"]*Receiver[^"]*)"/, 'Receiver', 'AT-UI-015', '§3.2');
grab(/android:name="([^"]*Provider[^"]*)"/, 'Provider', 'AT-UI-025', '§10.5');
grab(/<uses-permission android:name="([^"]+)"/, 'Permission', 'AT-UI-014', '§4.11');

// --- 平台路由 (14) ---
const routeFile = 'app/src/main/java/top/xjunz/tasker/ui/platform/navigation/PlatformRoute.kt';
const rl = readLines(routeFile);
const routeSpec = {
  HOME:'§4.1', TASKS:'§4.2', DETAIL:'§4.3', EDITOR:'§4.4', TEMPLATES:'§4.5', TOOLS:'§4.6',
  INBOX:'§4.7', LOGS:'§4.8', RUN:'§4.9', SETTINGS:'§4.10', PERMISSIONS:'§4.11', SIGNAL:'§4.12', LLM:'§4.13', SYSTEM:'§4.14'
};
const routeTask = {
  HOME:'AT-UI-004', TASKS:'AT-UI-005', DETAIL:'AT-UI-006', EDITOR:'AT-UI-007', TEMPLATES:'AT-UI-008',
  TOOLS:'AT-UI-009', INBOX:'AT-UI-010', LOGS:'AT-UI-011', RUN:'AT-UI-012', SETTINGS:'AT-UI-013',
  PERMISSIONS:'AT-UI-014', SIGNAL:'AT-UI-015', LLM:'AT-UI-016', SYSTEM:'AT-UI-017'
};
const seenRoutes = new Set();
rl.forEach((ln, i) => {
  const m = ln.match(/^\s*([A-Z]+)\("([a-z]+)",/);
  if (m) {
    const name = m[1], key = m[2];
    if (routeSpec[name] && !seenRoutes.has(name)) {
      seenRoutes.add(name);
      push('ui/platform', 'Route', `${routeFile}:${i+1} (${key})`, routeSpec[name], routeTask[name]);
    }
  }
});

// --- 平台页面文件 ---
const pagesDir = path.join(repo, 'app/src/main/java/top/xjunz/tasker/ui/platform/pages');
if (fs.existsSync(pagesDir)) {
  for (const f of fs.readdirSync(pagesDir).filter(f=>f.endsWith('.kt') && !/PageBound|Host|Kit/.test(f))) {
    const rel = path.relative(repo, path.join(pagesDir,f)).replace(/\\/g,'/');
    const route = f.replace('Page.kt','').toUpperCase();
    push('ui/platform/pages', 'Page', rel+':1', routeSpec[route]||'', routeTask[route]||'', f);
  }
}

// --- 网络入口 ---
const signalHub = 'app/src/main/java/top/xjunz/tasker/task/signal/SignalHub.kt';
const shl = readLines(signalHub);
shl.forEach((ln,i)=>{ if (/8765|signal|\/poll|serverSocket|bind/i.test(ln) && i < 200) { if (/\b(port|8765|bind\(|ServerSocket|\/signal|\/poll)/.test(ln)) push('task/signal','Network',`${signalHub}:${i+1}`,'§4.12','AT-UI-015', ln.trim().slice(0,60)); } });

// --- 存储入口 ---
const storage = 'app/src/main/java/top/xjunz/tasker/task/storage/TaskStorage.kt';
const stl = readLines(storage);
stl.forEach((ln,i)=>{ if (/fun (load|persist|save|delete|import|export)/i.test(ln)) push('task/storage','Storage',`${storage}:${i+1}`,'§10.5','AT-UI-025', ln.trim().slice(0,60)); });

// --- 设置项 (Preferences) ---
const prefs = path.join(repo,'app/src/main/java/top/xjunz/tasker/Preferences.kt');
const pl = fs.existsSync(prefs) ? readLines('app/src/main/java/top/xjunz/tasker/Preferences.kt') : [];
pl.forEach((ln,i)=>{ const m = ln.match(/var\s+(\w+)\s*(?::|=|by)/); if (m && /ui|theme|density|motion|log|snapshot|signal|llm|operating/i.test(m[1])) push('Preferences','Setting',`app/src/main/java/top/xjunz/tasker/Preferences.kt:${i+1} (${m[1]})`,'§4.10','AT-UI-013'); });

// --- Applet 注册表（计数） ---
const regDir = path.join(repo,'app/src/main/java/top/xjunz/tasker/task/applet/option/registry');
if (fs.existsSync(regDir)) {
  for (const f of fs.readdirSync(regDir).filter(f=>f.endsWith('.kt'))) {
    push('task/applet', 'AppletRegistry', `app/src/main/java/top/xjunz/tasker/task/applet/option/registry/${f}:1`, '§4.4', 'AT-UI-007', f);
  }
}

// --- CSV ---
const cols = ['module','kind','entry','ui_spec','task_id','note'];
const esc = v => /[",\n]/.test(String(v)) ? '"'+String(v).replace(/"/g,'""')+'"' : String(v);
const lines = [cols.join(',')];
for (const r of rows) lines.push(cols.map(k=>esc(r[k])).join(','));
const out = path.join(auditDir,'inventory.csv');
fs.writeFileSync(out, lines.join('\n')+'\n', 'utf8');

// --- 汇总 ---
const byKind = {};
for (const r of rows) byKind[r.kind] = (byKind[r.kind]||0)+1;
console.log(`inventory rows: ${rows.length}`);
console.log(JSON.stringify(byKind, null, 2));
console.log(`wrote: ${path.relative(repo,out)}`);
