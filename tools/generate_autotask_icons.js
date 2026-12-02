#!/usr/bin/env node
/*
 * Generate the 39 AutoTask prototype icon drawables + ICON_MAP.
 *
 * Source of truth: design/final/icon-map.json (generated here).
 * Existing bottom-nav assets are never overwritten: their bytes are part of
 * the 4-tab contract and are verified by tools/check_icon_map.js.
 */
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const root = process.cwd();
const appDir = path.join(root, 'app', 'src', 'main', 'res', 'drawable');
const designDir = path.join(root, 'design', 'final', 'android', 'res', 'drawable');
const mapJsonPath = path.join(root, 'design', 'final', 'icon-map.json');
const mapMdPath = path.join(root, 'design', 'final', 'ICON_MAP.md');

const existingBottomNav = {
  i_home: 'ic_autotask_home',
  i_tasks: 'ic_autotask_tasks',
  i_templates: 'ic_autotask_templates',
  i_tools: 'ic_autotask_tools'
};

// symbol -> { drawable, pages, paths, width? }
const symbols = {
  'i-back': { drawable: 'ic_autotask_back', pages: ['detail', 'editor', 'logs', 'settings', 'signal'], paths: ['M19,12H5M11,6l-6,6 6,6'] },
  'i-check': { drawable: 'ic_autotask_check', pages: ['templates', 'inbox', 'settings'], paths: ['M4,12l5,5L20,7'] },
  'i-info': { drawable: 'ic_autotask_info', pages: ['home', 'detail', 'settings'], paths: ['M12,3a9,9 0 1 0,0 18a9,9 0 1 0,0 -18', 'M12,10v6M12,7h.01'] },
  'i-eye': { drawable: 'ic_autotask_eye', pages: ['detail', 'signal'], paths: ['M2,12s4,-6 10,-6 10,6 10,6 -4,6 -10,6S2,12 2,12z', 'M12,9a3,3 0 1 0,0 6a3,3 0 1 0,0 -6'] },
  'i-edit': { drawable: 'ic_autotask_edit', pages: ['detail', 'editor', 'tasks'], paths: ['M4,20h4L19,9l-4,-4L4,16v4z', 'M14,6l4,4'] },
  'i-layers': { drawable: 'ic_autotask_layers', pages: ['templates', 'home'], paths: ['M12,3l9,5 -9,5 -9,-5z', 'M3,13l9,5 9,-5'] },
  'i-search': { drawable: 'ic_autotask_search', pages: ['tasks', 'templates'], paths: ['M11,4a7,7 0 1 0,0 14a7,7 0 1 0,0 -14', 'M16,16l4,4'] },
  'i-shield': { drawable: 'ic_autotask_shield', pages: ['settings', 'permissions', 'signal'], paths: ['M12,3l7,3v6c0,4 -3,7 -7,9 -4,-2 -7,-5 -7,-9V6z', 'M9,12l2,2 4,-4'] },
  'i-chev': { drawable: 'ic_autotask_chevron', pages: ['templates', 'tools', 'settings'], paths: ['M9,5l7,7 -7,7'] },
  'i-play': { drawable: 'ic_autotask_play', pages: ['run', 'detail'], paths: ['M8,5l11,7 -11,7z'] },
  'i-alert': { drawable: 'ic_autotask_alert', pages: ['logs', 'inbox', 'home'], paths: ['M12,3l9,17H3z', 'M12,9v5M12,17h.01'] },
  'i-bell': { drawable: 'ic_autotask_bell', pages: ['home', 'inbox'], paths: null },
  'i-signal': { drawable: 'ic_autotask_signal', pages: ['signal', 'home'], paths: ['M4,18v-4M9,18v-7M14,18v-10M19,18v-13'] },
  'i-download': { drawable: 'ic_autotask_download', pages: ['logs', 'tools'], paths: ['M12,4v10M7,10l5,5 5,-5M5,20h14'] },
  'i-drag': { drawable: 'ic_autotask_drag', pages: ['editor', 'tasks'], paths: ['M7,6h1M11,6h1M15,6h1M7,12h1M11,12h1M15,12h1M7,18h1M11,18h1M15,18h1'], width: 2.4 },
  'i-file': { drawable: 'ic_autotask_file', pages: ['templates', 'tools'], paths: ['M6,3h8l4,4v14H6z', 'M14,3v4h4'] },
  'i-share': { drawable: 'ic_autotask_share', pages: ['detail', 'tools'], paths: ['M8,12l8,-5M8,12l8,5', 'M6,10a2,2 0 1 0,0 4a2,2 0 1 0,0 -4', 'M18,5a2,2 0 1 0,0 4a2,2 0 1 0,0 -4', 'M18,15a2,2 0 1 0,0 4a2,2 0 1 0,0 -4'] },
  'i-settings': { drawable: 'ic_autotask_settings', pages: ['settings', 'tools'], paths: ['M12,8a4,4 0 1 0,0 8a4,4 0 1 0,0 -8', 'M12,2v3M12,19v3M4.9,4.9l2.1,2.1M17,17l2.1,2.1M2,12h3M19,12h3M4.9,19.1l2.1,-2.1M17,7l2.1,-2.1'] },
  'i-activity': { drawable: 'ic_autotask_activity', pages: ['home', 'logs'], paths: ['M3,12h4l2,-6 4,12 2,-6h6'] },
  'i-upload': { drawable: 'ic_autotask_upload', pages: ['templates', 'tools'], paths: ['M12,20V10M7,14l5,-5 5,5M5,4h14'] },
  'i-list': { drawable: 'ic_autotask_list', pages: ['tasks', 'logs'], paths: ['M8,6h12M8,12h12M8,18h12M4,6h.01M4,12h.01M4,18h.01'] },
  'i-cpu': { drawable: 'ic_autotask_cpu', pages: ['tools', 'home'], paths: ['M7,7h10v10H7z', 'M10,10h4v4h-4z', 'M9,3v4M15,3v4M9,17v4M15,17v4M3,9h4M17,9h4M3,15h4M17,15h4'] },
  'i-tasks': { drawable: 'ic_autotask_tasks', pages: ['nav:tasks'], paths: null },
  'i-plus': { drawable: 'ic_autotask_plus', pages: ['tasks', 'templates'], paths: null },
  'i-tools': { drawable: 'ic_autotask_tools', pages: ['nav:tools'], paths: null },
  'i-refresh': { drawable: 'ic_autotask_refresh', pages: ['home', 'logs'], paths: ['M20,12a8,8 0 1 1 -2.3,-5.7M20,4v5h-5'] },
  'i-zap': { drawable: 'ic_autotask_zap', pages: ['home', 'templates'], paths: ['M13,2L4,14h7l-1,8 9,-12h-7z'] },
  'i-x': { drawable: 'ic_autotask_close', pages: ['inbox', 'tasks'], paths: ['M6,6l12,12M18,6L6,18'] },
  'i-home': { drawable: 'ic_autotask_home', pages: ['nav:home'], paths: null },
  'i-clock': { drawable: 'ic_autotask_clock', pages: ['logs', 'run'], paths: ['M12,3a9,9 0 1 0,0 18a9,9 0 1 0,0 -18', 'M12,7v5l3,2'] },
  'i-more': { drawable: 'ic_autotask_more', pages: ['tasks', 'detail'], paths: ['M12,6h.01M12,12h.01M12,18h.01'], width: 2.4 },
  'i-moon': { drawable: 'ic_autotask_moon', pages: ['home', 'settings'], paths: ['M20,14.5A8,8 0 0 1 9.5,4 8.2,8.2 0 1 0 20,14.5z'] },
  'i-message': { drawable: 'ic_autotask_message', pages: ['inbox'], paths: ['M4,4h16v12H8l-4,4z'] },
  'i-folder': { drawable: 'ic_autotask_folder', pages: ['templates'], paths: ['M3,6h7l2,2h9v11H3z'] },
  'i-battery': { drawable: 'ic_autotask_battery', pages: ['home'], paths: ['M3,8h16v8H3z', 'M21,10v4', 'M5,10h8v4H5z'] },
  'i-arrowright': { drawable: 'ic_autotask_arrow_right', pages: ['home', 'tools'], paths: ['M4,12h15M13,6l6,6 -6,6'] },
  'i-terminal': { drawable: 'ic_autotask_terminal', pages: ['tools'], paths: ['M4,5h16v14H4z', 'M7,9l3,3 -3,3M12,15h5'] },
  'i-app': { drawable: 'ic_autotask_app', pages: ['templates', 'tools'], paths: ['M4,4h6v6H4zM14,4h6v6h-6zM4,14h6v6H4zM14,14h6v6h-6z'] },
  'i-trash': { drawable: 'ic_autotask_trash', pages: ['tasks', 'detail'], paths: ['M4,7h16M9,7V5h6v2M6,7l1,13h10l1,-13M10,11v6M14,11v6'] }
};

const bottomNav = [
  { menuId: 'nav_home', label: '工作台', drawable: 'ic_autotask_home' },
  { menuId: 'nav_tasks', label: '任务', drawable: 'ic_autotask_tasks' },
  { menuId: 'nav_templates', label: '模板', drawable: 'ic_autotask_templates' },
  { menuId: 'nav_tools', label: '工具', drawable: 'ic_autotask_tools' }
];

function vector(spec) {
  const paths = spec.paths.map((d) => {
    const width = spec.width || 1.6;
    return `    <path android:pathData="${d}" android:strokeColor="#FF000000" android:strokeWidth="${width}" android:strokeLineCap="round" android:strokeLineJoin="round" android:fillColor="@android:color/transparent" />`;
  }).join('\n');
  return `<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp"
    android:viewportWidth="24" android:viewportHeight="24">
${paths}
</vector>
`;
}

function sha256(file) {
  return crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');
}

fs.mkdirSync(appDir, { recursive: true });
fs.mkdirSync(designDir, { recursive: true });

const entries = [];
for (const [symbol, spec] of Object.entries(symbols)) {
  const appFile = path.join(appDir, `${spec.drawable}.xml`);
  const designFile = path.join(designDir, `${spec.drawable}.xml`);
  if (spec.paths) {
    const xml = vector(spec);
    fs.writeFileSync(appFile, xml, 'utf8');
    fs.writeFileSync(designFile, xml, 'utf8');
  }
  if (!fs.existsSync(appFile)) {
    throw new Error(`missing drawable for ${symbol}: ${appFile}`);
  }
  entries.push({
    symbol,
    drawable: spec.drawable,
    pages: spec.pages,
    sha256: sha256(appFile),
    bytes: fs.statSync(appFile).size
  });
}

const payload = {
  version: '1.0.0',
  prototype: 'design/final/autotask-ui-final-v2.html',
  generatedBy: 'tools/generate_autotask_icons.js',
  symbols: entries,
  bottomNav
};
fs.writeFileSync(mapJsonPath, `${JSON.stringify(payload, null, 2)}\n`, 'utf8');

const lines = [
  '# AutoTask 图标映射（39 个原型使用点）',
  '',
  '> 机器源：`design/final/icon-map.json`；生成器：`tools/generate_autotask_icons.js`；校验：`node tools/check_icon_map.js`。',
  '> 范围：`design/final/autotask-ui-final-v2.html` 的 39 个唯一 `<use href="#i-*">` 引用。',
  '',
  '## 39 个使用点',
  '',
  '| # | prototype symbol | drawable | used by | sha256 (12) |',
  '|---|---|---|---|---|',
  ...entries.map((e, i) => `| ${i + 1} | \`${e.symbol}\` | \`@drawable/${e.drawable}\` | ${e.pages.join(', ')} | \`${e.sha256.slice(0, 12)}\` |`),
  '',
  '## 4 个底栏图标（逐字节契约）',
  '',
  '| menu id | label | drawable | sha256 (12) |',
  '|---|---|---|---|',
  ...bottomNav.map((n) => `| ${n.menuId} | ${n.label} | \`@drawable/${n.drawable}\` | \`${sha256(path.join(appDir, n.drawable + '.xml')).slice(0, 12)}\` |`),
  '',
  '## 尺寸 token',
  '',
  '- 16dp：行内状态/次级提示',
  '- 20dp：列表、卡片、按钮内图标（默认）',
  '- 24dp：底栏、工具栏、空态主图标',
  '- 禁止 18/22/28/32dp 等非 token 图标尺寸。',
  ''
];
fs.writeFileSync(mapMdPath, lines.join('\n'), 'utf8');

console.log(`generated ${entries.length} symbol mappings; ${payload.symbols.length} entries`);
console.log(`wrote ${mapJsonPath}`);
console.log(`wrote ${mapMdPath}`);
