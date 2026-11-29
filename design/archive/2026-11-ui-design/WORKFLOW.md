# AutoTask UI 改造 Workflow

> **这是 24 条设计交接版，不是全量工程实现。**
> 全量实现（30 条 / 6 Gate / feature flag / 回滚）见 `IMPLEMENTATION_PLAN.md` 与 `workflow-tasks-full.json`。
> 本文 P0 的“旧 5 tab 不再出现”仅指新壳默认路径；全量版要求 flag 关闭时旧 5 tab 原样保留。

> 目标：把 `design/final/autotask-ui-final.html` 的视觉与 IA 落到 Android 现有 Material3 Views 栈。
> 原则：先 token/壳，再页面；页面可并行，但共享组件必须先冻结。每任务独立分支、独立验收、可回滚。

---

## 1. 怎么用

1. 先读 `UI_SPEC.md` 的 §2、§3、§10，确认 IA、全局壳、Android 栈。
2. 用 `workflow-tasks.json` 作为任务源；字段：
   - `id`：任务编号
   - `phase`：`P0`–`P4`
   - `depends_on`：前置任务
   - `files`：预期改动文件
   - `acceptance`：可勾选验收
   - `verify`：验证命令/页面
   - `status`：`todo` / `doing` / `done` / `blocked`
3. 执行顺序：只做依赖已 `done` 的任务；同一 `parallel_group` 可并行。
4. 每个任务一个分支：`ui/<id>-<slug>`；一个 PR；PR 描述直接复制 `acceptance`。
5. 不改任务引擎、存储格式、交易风控；UI 改造与引擎修复分开 PR。

---

## 2. 阶段与依赖

### P0 — 地基（必须先做）

| ID | 任务 | 依赖 | 产出 |
|---|---|---|---|
| AT-UI-001 | 冻结 IA / 路由 / 术语 | — | 4 一级 + 10 子页路由表；旧 5 tab 映射；术语表 |
| AT-UI-002 | Token / 主题 / 字体 | 001 | `tokens.json` + `colors_autotask.xml` + `dimens_autotask.xml` |
| AT-UI-003 | 全局壳 / 状态条 / 底导航 | 002 | 4 tab 壳、Live Bar、子页头、状态栏 |

**P0 退出条件**：`MainActivity` 能显示 4 tab；旧 5 tab 不再出现；亮/暗切换不重启；token 资源编译通过。

### P1 — 核心任务流（可并行）

| ID | 任务 | 依赖 | 并行组 |
|---|---|---|---|
| AT-UI-004 | 工作台 | 003 | core |
| AT-UI-005 | 任务库（分页/分组/批量） | 003 | core |
| AT-UI-006 | 任务详情 | 003,005 | core |
| AT-UI-007 | 流程编辑器 | 003,006 | editor |
| AT-UI-008 | 模板包 + 导入 | 003 | content |
| AT-UI-009 | 工具 / 服务卡 | 003 | service |
| AT-UI-010 | 收件箱逐条确认 | 003,009 | risk |
| AT-UI-011 | 运行日志 | 003,009 | service |
| AT-UI-012 | 运行详情 / 回放 | 003,011 | service |
| AT-UI-013 | 设置 | 003 | settings |
| AT-UI-014 | 权限与自启动 | 003,013 | settings |
| AT-UI-015 | SignalHub | 003,009 | service |
| AT-UI-016 | LLM 动作 | 003,009 | service |
| AT-UI-017 | 设计规范页 | 002,003 | design |

**P1 退出条件**：任务能创建/导入/启用/停用/删除；能进详情/编辑/运行/日志/回放；收件箱逐条确认；模板包可导入；工具页可达所有服务。

### P2 — 体验硬化

| ID | 任务 | 依赖 |
|---|---|---|
| AT-UI-018 | 亮/暗主题 QA | 004–017 |
| AT-UI-019 | 动效系统 | 003,004–017 |
| AT-UI-020 | 大数据/长列表性能 | 005,011 |
| AT-UI-021 | 长期运行/通知/恢复 | 003,009,011,014 |
| AT-UI-022 | 可访问性与文案 | 004–017 |

### P3 — Android 落地与发布

| ID | 任务 | 依赖 |
|---|---|---|
| AT-UI-023 | Android 组件 / 资源落地 | 002,003 |
| AT-UI-024 | 回归 / 验收 / 发布 | 001–023 |

---

## 3. 推荐执行顺序（单人）

```text
001 → 002 → 003
→ 004 → 005 → 006 → 007
→ 008 → 009 → 010 → 011 → 012
→ 013 → 014 → 015 → 016 → 017
→ 018 → 019 → 020 → 021 → 022
→ 023 → 024
```

双人并行：A 做 004/005/006/007；B 做 008/009/010/011/012；013–017 之后合流；018–022 由 QA/设计做。

---

## 4. 每个任务的验收模板

```markdown
## <ID> <title>

### 改动
- 文件：...
- 路由：...

### 验收
- [ ] 390×844 无横向滚动
- [ ] 亮/暗均通过
- [ ] 空/加载/错误状态齐全
- [ ] 触控 ≥48dp；正文 ≥12sp
- [ ] 返回栈正确
- [ ] 无硬编码 hex / 字号

### 验证
- 命令：...
- 截图：`previews/<id>-<page>-<theme>.png`
```

---

## 5. 验证命令

```powershell
# 构建
.\gradlew.bat :app:assembleDebug

# 单元测试
.\gradlew.bat :app:testDebugUnitTest

# 引擎测试
.\gradlew.bat :tasker-engine:test

# 预置任务 / 仓库门禁
node .\scripts\check_presets.js
node .\scripts\check_repo.js

# 可选：androidTest（先补 3 个新用例）
.\gradlew.bat :app:connectedDebugAndroidTest
```

> 注意：当前基线是 42 个 JVM 用例（app 28 + tasker-engine 14），androidTest 仅 3 个旧用例且未跑。UI 改造至少补：
> 1) 4 tab 导航；2) 任务行点击/开关；3) 收件箱逐条确认与撤销。

---

## 6. 功能开关与回滚

- 加 `ui_platform_v2` 远程/本地开关（默认开）；旧 5 tab 壳保留一个 release。
- 开关关闭：回到旧 `MainActivity` 5 tab；新页面路由仍可通过深链访问，便于灰度。
- 数据不回滚：新 UI 不改变任务格式；导入/导出仍用 `.xtsk/.xtsks`。
- 回滚触发：P0 崩溃率 > 0.5%、任务误触 > 3 次/千次、收件箱确认错误 > 0。
- 回滚只回 UI 壳，不回任务引擎；已导入的任务保留。

---

## 7. 风险与边界

| 风险 | 处理 |
|---|---|
| 5 tab → 4 tab 导致用户找不到“常驻/单次” | 任务库首屏给“常驻 31 / 一次性 17”筛选；首次进入给一次引导 |
| 智能中心拆解后 LLM/SignalHub 入口变深 | 工具页置顶服务卡；设置内保留快捷入口 |
| 事件合约仍被当成主功能 | 模板第 3 位 + 高风险标签 + 收件箱逐条；首页不出现行情 |
| 长列表卡顿 | Paging3 + DiffUtil + 缩略图采样；48 条首屏 ≤ 16 行 |
| 长期运行被系统杀 | 前台服务通知 + 电池优化引导 + 启动恢复；不静默 |
| 亮色对比不足 | token 双主题；正文 ≥4.5:1；禁用纯白/纯黑 |
| 改造范围蔓延到引擎 | PR 边界：UI 任务不修改 `tasker-engine`；引擎修复单独立项 |

---

## 8. 交付检查清单

- [ ] `autotask-ui-final.html` 可离线打开；14 路由、亮/暗、密度、动效可用。
- [ ] `tokens.json` JSON 合法；颜色/字号/间距与 HTML 一致。
- [ ] `android/` starter 资源可复制编译；不覆盖现有 app 源码。
- [ ] 8 张预览图（600×960）亮/暗各半；无临时 `_*.png`。
- [ ] `workflow-tasks.json` 24 条；依赖无环；每条有 acceptance/verify。
- [ ] `autotask-ui-kit.zip` 含全部资源。
- [ ] `UI_SPEC.md` 与 `WORKFLOW.md` 链接互相对齐。
