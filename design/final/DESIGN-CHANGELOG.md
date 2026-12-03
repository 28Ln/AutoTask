# AutoTask 设计变更日志

> 唯一原型：`design/final/autotask-ui-final-v2.html`
> 本文件只记录设计源、状态矩阵、token、组件契约的变更，不复制规格正文。
> 设计版本：`2.2.0`；项目版本：`2.1.0-fusion`，两者分开记录。

## 2026-12-03 · v2.2.0

- 设计 starter 与生产资源完成一次全量对账：53 个共享文件逐字节一致，其中 shell、任务行、Live Bar、字号/间距、文案、样式 6 个文件以生产收口版回写设计源；不再保留“设计 starter 比生产旧”的第二套资源。
- 14/14 页启用长内容态切换，状态矩阵达到 84/84 可切换；长内容列改为通用“数据名称”压力测试。
- 组件登记从 8 个扩到 15 个：新增 FilterRow、ChoiceSheet、Motion、TemplatesPage、LogsPage、InboxPage、SettingsPage；PlatformSheet/PageKit/TaskList 更新版本与使用点。
- 图标映射固定为 39/39 使用点，4 个底栏图标与生产资源逐字节一致。
- 新增 390×844dp 暗色设备证据：templates / tasks / tools / inbox / logs 五页空态或停止态；不把 5 张截图写成 14 页达标。
- 明确生产与原型边界：原型 84/84 是设计能力；生产设备证据 5/84；1:1 仍 0/14。

## 2026-12-02 · v2.1.0

- 唯一原型收敛到 `autotask-ui-final-v2.html`；旧 v1、A/B/C 变体、设计 zip 移出正式路径。
- 建立 `UI_SPEC.md`、`UI_STATE_MATRIX.md`、`ANDROID_1TO1_COMPOSITION.md`、`tokens.json`、`PROTOTYPE_INDEX.md`。
- 任务图收敛为 `repo-consolidation` 与 `ui-1to1-closeout` 两张；旧 34 条图移除。
- 设计 token 固定为 29 色、9 字阶、12 动效；建立 14 页路由与截图基线。

## 2026-12-01 · v2.0.0

- 平台壳改为 4 个一级 Tab（工作台 / 任务 / 模板 / 工具），14 个路由进入正式评审。
- 确立亮/暗、360/390/420、空/加载/错误/权限/长内容六态评审口径。
- 建立 1:1 评分硬门槛：单页 10/10 才算达标，不用平均分替代逐页结论。
