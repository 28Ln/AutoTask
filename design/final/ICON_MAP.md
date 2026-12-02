# AutoTask 图标映射（39 个原型使用点）

> 机器源：`design/final/icon-map.json`；生成器：`tools/generate_autotask_icons.js`；校验：`node tools/check_icon_map.js`。
> 范围：`design/final/autotask-ui-final-v2.html` 的 39 个唯一 `<use href="#i-*">` 引用。

## 39 个使用点

| # | prototype symbol | drawable | used by | sha256 (12) |
|---|---|---|---|---|
| 1 | `i-back` | `@drawable/ic_autotask_back` | detail, editor, logs, settings, signal | `13162a6cd30d` |
| 2 | `i-check` | `@drawable/ic_autotask_check` | templates, inbox, settings | `560ff3a7270e` |
| 3 | `i-info` | `@drawable/ic_autotask_info` | home, detail, settings | `924009105899` |
| 4 | `i-eye` | `@drawable/ic_autotask_eye` | detail, signal | `4ed04c146e1f` |
| 5 | `i-edit` | `@drawable/ic_autotask_edit` | detail, editor, tasks | `c003c6e2a8fc` |
| 6 | `i-layers` | `@drawable/ic_autotask_layers` | templates, home | `bb9752f985fa` |
| 7 | `i-search` | `@drawable/ic_autotask_search` | tasks, templates | `ea9d4e4d9c89` |
| 8 | `i-shield` | `@drawable/ic_autotask_shield` | settings, permissions, signal | `73893b6be32b` |
| 9 | `i-chev` | `@drawable/ic_autotask_chevron` | templates, tools, settings | `e842fc1dc5a9` |
| 10 | `i-play` | `@drawable/ic_autotask_play` | run, detail | `d2b6158d4e3a` |
| 11 | `i-alert` | `@drawable/ic_autotask_alert` | logs, inbox, home | `b775aabba52c` |
| 12 | `i-bell` | `@drawable/ic_autotask_bell` | home, inbox | `633e1e4a80c4` |
| 13 | `i-signal` | `@drawable/ic_autotask_signal` | signal, home | `c21724145fe8` |
| 14 | `i-download` | `@drawable/ic_autotask_download` | logs, tools | `fc2957ff4716` |
| 15 | `i-drag` | `@drawable/ic_autotask_drag` | editor, tasks | `de13ee4749bf` |
| 16 | `i-file` | `@drawable/ic_autotask_file` | templates, tools | `fd45afe61dcf` |
| 17 | `i-share` | `@drawable/ic_autotask_share` | detail, tools | `5e78df30962a` |
| 18 | `i-settings` | `@drawable/ic_autotask_settings` | settings, tools | `1ff0d65bc72b` |
| 19 | `i-activity` | `@drawable/ic_autotask_activity` | home, logs | `2cfa69cd41ed` |
| 20 | `i-upload` | `@drawable/ic_autotask_upload` | templates, tools | `7a7541e69cd1` |
| 21 | `i-list` | `@drawable/ic_autotask_list` | tasks, logs | `9f5261288109` |
| 22 | `i-cpu` | `@drawable/ic_autotask_cpu` | tools, home | `72e386728436` |
| 23 | `i-tasks` | `@drawable/ic_autotask_tasks` | nav:tasks | `2b3cc191a6f4` |
| 24 | `i-plus` | `@drawable/ic_autotask_plus` | tasks, templates | `8e34be1c70c8` |
| 25 | `i-tools` | `@drawable/ic_autotask_tools` | nav:tools | `f5a012f63321` |
| 26 | `i-refresh` | `@drawable/ic_autotask_refresh` | home, logs | `8fafdbe985e1` |
| 27 | `i-zap` | `@drawable/ic_autotask_zap` | home, templates | `1ea57e613be6` |
| 28 | `i-x` | `@drawable/ic_autotask_close` | inbox, tasks | `66f44579ecfa` |
| 29 | `i-home` | `@drawable/ic_autotask_home` | nav:home | `04697319da68` |
| 30 | `i-clock` | `@drawable/ic_autotask_clock` | logs, run | `6381b0cc7ad3` |
| 31 | `i-more` | `@drawable/ic_autotask_more` | tasks, detail | `634c61da2892` |
| 32 | `i-moon` | `@drawable/ic_autotask_moon` | home, settings | `7432ba2d209c` |
| 33 | `i-message` | `@drawable/ic_autotask_message` | inbox | `bb9abdfecb07` |
| 34 | `i-folder` | `@drawable/ic_autotask_folder` | templates | `ffadea92ea5c` |
| 35 | `i-battery` | `@drawable/ic_autotask_battery` | home | `20c6559f8134` |
| 36 | `i-arrowright` | `@drawable/ic_autotask_arrow_right` | home, tools | `a3f5bf120f0e` |
| 37 | `i-terminal` | `@drawable/ic_autotask_terminal` | tools | `8cd09577c592` |
| 38 | `i-app` | `@drawable/ic_autotask_app` | templates, tools | `dcbd9eeb04e5` |
| 39 | `i-trash` | `@drawable/ic_autotask_trash` | tasks, detail | `10f923c49372` |

## 4 个底栏图标（逐字节契约）

| menu id | label | drawable | sha256 (12) |
|---|---|---|---|
| nav_home | 工作台 | `@drawable/ic_autotask_home` | `04697319da68` |
| nav_tasks | 任务 | `@drawable/ic_autotask_tasks` | `2b3cc191a6f4` |
| nav_templates | 模板 | `@drawable/ic_autotask_templates` | `f4e49a4042a2` |
| nav_tools | 工具 | `@drawable/ic_autotask_tools` | `f5a012f63321` |

## 尺寸 token

- 16dp：行内状态/次级提示
- 20dp：列表、卡片、按钮内图标（默认）
- 24dp：底栏、工具栏、空态主图标
- 禁止 18/22/28/32dp 等非 token 图标尺寸。
