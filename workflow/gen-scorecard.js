#!/usr/bin/env node
/*
 * gen-scorecard.js — 生成评分卡骨架（五维 × 模块）
 * - 初始全 E0（无证据=0），rsi.ps1 负责加权汇总到 5 分制
 * - 每轮 RSI 修复后，用 --set module,dimension,score,evidence,note 覆写单条
 * 输出: docs/audit/scorecard.csv + docs/audit/scorecard.md
 */
const fs = require('fs');
const path = require('path');

const repo = path.resolve(__dirname, '..');
const auditDir = path.join(repo, 'docs', 'audit');
fs.mkdirSync(auditDir, { recursive: true });

// ASCII codes avoid PS 5.1 Import-Csv encoding pitfalls. Weight: func30/ux20/design20/robust15/maint15
const DIMS = ['func','ux','design','robust','maint'];
const DIM_LABEL = { func:'功能完整', ux:'可用交互', design:'设计一致', robust:'健壮异常', maint:'可测试可维护' };
const MODULES = [
  'shell',            // 全局壳 / Live Bar / 底部导航
  'home', 'tasks', 'detail', 'editor', 'templates', 'tools',
  'inbox', 'logs', 'run', 'settings', 'permissions', 'signal', 'llm', 'system',
  'engine',           // tasker-engine / 信号 / 风控
  'delivery',         // 构建 / 测试 / 门禁 / 回滚
];

const csvPath = path.join(auditDir, 'scorecard.csv');
const existing = new Map();
if (fs.existsSync(csvPath)) {
  const lines = fs.readFileSync(csvPath, 'utf8').split(/\r?\n/).filter(Boolean);
  const head = lines.shift().split(',');
  if (head.join(',') === 'module,dimension,score,evidence,note') {
    for (const ln of lines) {
      const [m,d,s,e,...rest] = ln.split(',');
      existing.set(`${m}|${d}`, { score: s, evidence: e, note: rest.join(',') });
    }
  }
}

const rows = [];
for (const m of MODULES) {
  for (const d of DIMS) {
    const prev = existing.get(`${m}|${d}`);
    rows.push({
      module: m, dimension: d,
      score: prev ? prev.score : 0,
      evidence: prev ? prev.evidence : 'E0',
      note: prev ? prev.note : '未验证',
    });
  }
}

const esc = v => /[",\n]/.test(String(v)) ? '"'+String(v).replace(/"/g,'""')+'"' : String(v);
const lines = ['module,dimension,score,evidence,note'];
for (const r of rows) lines.push([r.module,r.dimension,r.score,r.evidence,r.note].map(esc).join(','));
fs.writeFileSync(csvPath, lines.join('\n') + '\n', 'utf8');

// md 摘要
const md = ['# Scorecard — AutoTask 阶段 3', '',
  '> 五维加权：功能完整 30 / 可用交互 20 / 设计一致 20 / 健壮异常 15 / 可测试可维护 15。',
  '> 每格 0–5，证据等级 E0(无=0)/E1(静态)/E2(自动测试)/E3(真机)。综合分由 `workflow/rsi.ps1` 汇总，勿手改本表分数口径。', '',
  '| 模块 | ' + DIMS.map(d=>DIM_LABEL[d]).join(' | ') + ' |',
  '|---|' + DIMS.map(()=>'---').join('|') + '|'];
for (const m of MODULES) {
  const cells = DIMS.map(d => { const r = rows.find(x=>x.module===m&&x.dimension===d); return `${r.score}/${r.evidence}`; });
  md.push('| ' + m + ' | ' + cells.join(' | ') + ' |');
}
fs.writeFileSync(path.join(auditDir,'scorecard.md'), md.join('\n')+'\n','utf8');
console.log(`scorecard rows: ${rows.length} (${MODULES.length} modules x ${DIMS.length} dims)`);
