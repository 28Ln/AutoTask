# AutoTask Icons

## 1. 已提供的 Android vector

| 文件 | 用途 | 来源 |
|---|---|---|
| `ic_autotask_home.xml` | 工作台 tab | HTML `#i-home` |
| `ic_autotask_tasks.xml` | 任务 tab | HTML `#i-tasks` |
| `ic_autotask_templates.xml` | 模板 tab | HTML `#i-layers` |
| `ic_autotask_tools.xml` | 工具 tab | HTML `#i-tools` |
| `ic_autotask_plus.xml` | 新建任务 | HTML `#i-plus` |
| `ic_autotask_bell.xml` | 通知 / 收件箱 | HTML `#i-bell` |

规则：24dp viewport、1.5dp stroke、圆头；Android 里用 `app:tint` 或 `itemIconTint` 上色，不把颜色烘进 vector。

## 2. HTML 其余 symbol 映射

优先使用 **Material Symbols Rounded**（Apache 2.0），保持 24dp 网格、1.5 stroke、圆头。名称可直接在 Material Symbols 官网搜索：

| HTML id | 建议 Material Symbols | 用途 |
|---|---|---|
| `i-search` | `search` | 搜索 |
| `i-filter`（如有） | `filter_list` | 筛选 |
| `i-settings` | `settings` | 设置 |
| `i-chev` | `chevron_right` | 进入 |
| `i-back` | `arrow_back` | 返回 |
| `i-more` | `more_horiz` | 更多 |
| `i-play` | `play_arrow` | 运行 |
| `i-pause` | `pause` | 暂停 |
| `i-stop` | `stop` | 停止 |
| `i-check` | `check` | 成功/选中 |
| `i-x` | `close` | 关闭 |
| `i-alert` | `warning` | 警告 |
| `i-info` | `info` | 说明 |
| `i-sun` | `light_mode` | 亮色 |
| `i-moon` | `dark_mode` | 暗色 |
| `i-clock` | `schedule` | 计时/历史 |
| `i-signal` | `signal_cellular_alt` | 信号 |
| `i-shield` | `shield` | 安全 |
| `i-key` | `key` | Token |
| `i-cpu` | `memory` | LLM/引擎 |
| `i-file` | `description` | 文件/日志 |
| `i-folder` | `folder` | 导入 |
| `i-trash` | `delete` | 删除 |
| `i-share` | `ios_share` | 分享 |
| `i-edit` | `edit` | 编辑 |
| `i-activity` | `monitor_heart` | 运行状态 |
| `i-download` | `download` | 导出 |
| `i-upload` | `upload` | 导入 |
| `i-terminal` | `terminal` | Shizuku/Shell |
| `i-lock` | `lock` | 权限 |
| `i-zap` | `bolt` | 快速动作 |
| `i-refresh` | `refresh` | 重试 |
| `i-eye` | `visibility` | 控件拾取/可见 |
| `i-drag` | `drag_indicator` | 拖拽 |
| `i-wallet` | `account_balance_wallet` | 交易场景包 |
| `i-message` | `chat` | 微信/消息 |
| `i-calendar` | `calendar_month` | 定时 |
| `i-battery` | `battery_full` | 电池优化 |
| `i-app` | `apps` | applet/应用 |
| `i-list` | `list` | 列表 |
| `i-arrowright` | `arrow_forward` | 进入 |
| `i-arrowdown` | `arrow_downward` | 下载/下降 |
| `i-arrowup` | `arrow_upward` | 上升 |

## 3. 使用规则

- 导航图标 24dp；行内图标 20dp；状态点 4dp。
- 图标颜色走语义色：accent / text-3 / red / amber / green；不新造颜色。
- 不用 emoji 当图标；不用截图切图；不用多套线宽。
- 高风险图标（交易场景）只出现在模板包/收件箱，不出现首页主导航。
