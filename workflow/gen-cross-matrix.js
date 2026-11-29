#!/usr/bin/env node
/*
 * gen-cross-matrix.js — 生成交叉测试用例（pairwise + 高风险全组合）
 * 输出:
 *   docs/audit/cross-matrix-cases.json  (cross-test.ps1 消费)
 *   docs/audit/cross-matrix.csv         (人读矩阵: 用例 × 维度 × 覆盖状态占位)
 *
 * 不做全笛卡尔：自动用例 = 14 路由 × 2 主题(390屏) + 关键4路由 × 2 屏 × 2 主题
 *             手工用例 = 必测 12 条 + 高风险组合(权限/长数据/服务/旋转)
 */
const fs = require('fs');
const path = require('path');

const repo = path.resolve(__dirname, '..');
const auditDir = path.join(repo, 'docs', 'audit');
fs.mkdirSync(auditDir, { recursive: true });

const ROUTES = ['home','tasks','detail','editor','templates','tools','inbox','logs','run','settings','permissions','signal','llm','system'];
const THEMES = ['light','dark'];
const KEY_ROUTES = ['home','tasks','settings','signal'];
const SCREENS = ['360','420'];

const cases = [];
let n = 0;
const id = (p) => `${p}-${String(++n).padStart(3,'0')}`;

// --- AUTO: 14 路由 × 2 主题 @390 ---
for (const r of ROUTES) {
  for (const t of THEMES) {
    cases.push({ id: id('AUTO'), route: r, state: 'normal', theme: t, density: 'standard', screen: '390', lifecycle: 'cold', permission: 'granted', service: 'stopped', auto: true, expect: `${r} 冷启动可达且无崩溃（${t}）` });
  }
}
// --- AUTO: 关键路由 × 2 额外屏宽 × 2 主题 ---
for (const r of KEY_ROUTES) {
  for (const s of SCREENS) {
    for (const t of THEMES) {
      cases.push({ id: id('AUTO'), route: r, state: 'normal', theme: t, density: 'standard', screen: s, lifecycle: 'cold', permission: 'granted', service: 'stopped', auto: true, expect: `${r} 在 ${s}dp 无横向滚动/截断（${t}）` });
    }
  }
}

// --- MANUAL: 必测 12 条 ---
const MUST12 = [
  ['home','normal','冷启动 → 工作台首屏（4 指标/正在执行/收件箱/最近运行/平台检查）','冷启动 App 落在工作台，七块齐全'],
  ['editor','normal','新建任务 → 编辑器保存往返','新任务落盘，详情更新时间变化'],
  ['editor','normal','编辑条件（节点编辑）→ 保存','节点值更新并回详情'],
  ['run','normal','运行一次任务 → 运行详情','运行记录出现，状态/耗时正确'],
  ['inbox','normal','收件箱确认（逐条）','确认后仅放行对应条目'],
  ['inbox','normal','5 秒撤销窗口','撤销后不执行'],
  ['templates','normal','模板导入 .xtsks（冲突保留两者）','任务数增加，冲突策略生效'],
  ['tasks','long','任务库长列表分页（220 条）','首屏 14，滚动按页追加'],
  ['logs','long','日志分页 / 2000 条边界','按页加载，头部固定'],
  ['permissions','permission-denied','权限被拒（通知/无障碍）','显示拒绝影响，不崩溃，可重试'],
  ['home','normal','服务被杀后恢复','前台恢复，Live Bar 反映服务态'],
  ['signal','normal','信号入口（SignalHub）测试信号','测试信号只入队不触发下单'],
];
for (const [route, state, scenario, expect] of MUST12) {
  cases.push({ id: id('MAN'), route, state, theme: 'light', density: 'standard', screen: '390', lifecycle: 'interactive', permission: state==='permission-denied'?'denied':'granted', service: 'stopped', auto: false, scenario, expect });
}

// --- MANUAL: 高风险附加组合 ---
const EXTRA = [
  ['settings','normal','dark','主题即时切换（暗→亮→系统）','同一 ActivityRecord 不重建，立即生效'],
  ['settings','normal','light','密度切换（标准/紧凑）','列表行高变化，不重叠'],
  ['home','error','dark','工作台错误态','显示可行动错误文案 + 重试'],
  ['tasks','empty','light','任务库空态','空态文案 + 去创建'],
  ['editor','normal','dark','流程编辑器亮/暗','弹窗可读，节点编辑可用'],
  ['run','error','light','运行失败 → 失败步重试','从失败步重试生成新记录'],
  ['permissions','permission-denied','dark','权限拒绝 + 暗色','横幅单一待处理，不责备文案'],
  ['llm','normal','light','LLM 测试连接（无 key）','给出可行动提示，不崩溃'],
  ['signal','normal','dark','token 掩码 + 二次确认复制','需二次确认才复制'],
  ['system','normal','dark','设计规范六块 token','色/字/间距/圆角/状态/动效齐全'],
];
for (const [route, state, theme, scenario, expect] of EXTRA) {
  cases.push({ id: id('MAN'), route, state, theme, density: 'standard', screen: '390', lifecycle: 'interactive', permission: state==='permission-denied'?'denied':'granted', service: 'stopped', auto: false, scenario, expect });
}
// --- MANUAL: 生命周期高风险 ---
for (const lc of ['rotation','process-killed','low-memory']) {
  cases.push({ id: id('MAN'), route: 'tasks', state: 'normal', theme: 'light', density: 'standard', screen: '390', lifecycle: lc, permission: 'granted', service: 'stopped', auto: false, scenario: `生命周期: ${lc}`, expect: '状态不丢，无崩溃' });
}

// --- 写 cases.json ---
const casesPath = path.join(auditDir, 'cross-matrix-cases.json');
fs.writeFileSync(casesPath, JSON.stringify(cases, null, 2), 'utf8');

// --- 写人读 CSV ---
const cols = ['id','route','state','theme','density','screen','lifecycle','permission','service','auto','scenario','expect','covered'];
const esc = (v) => {
  const s = (v === undefined || v === null) ? '' : String(v);
  return /[",\n]/.test(s) ? '"' + s.replace(/"/g,'""') + '"' : s;
};
const lines = [cols.join(',')];
for (const c of cases) {
  const row = cols.map(k => k === 'covered' ? 'NOT-RUN' : c[k]);
  lines.push(row.map(esc).join(','));
}
const csvPath = path.join(auditDir, 'cross-matrix.csv');
fs.writeFileSync(csvPath, lines.join('\n') + '\n', 'utf8');

const auto = cases.filter(c=>c.auto).length;
const manual = cases.length - auto;
console.log(`cases: ${cases.length} (auto=${auto}, manual=${manual})`);
console.log(`wrote: ${path.relative(repo, casesPath)}`);
console.log(`wrote: ${path.relative(repo, csvPath)}`);
