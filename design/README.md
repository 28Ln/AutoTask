# Design 目录

## 活跃

| 目录 | 用途 |
|---|---|
| `final/` | 用户已选方案 A 的最终高保真、规范、token、starter、预览；唯一设计基准 |

## 归档 / 历史

| 目录 | 状态 |
|---|---|
| `archive/2026-11-ui-variants/` | 旧平台三套变体（A/B/C）与旧 01/02/03；只读 |
| `archive/2026-11-ui-design/` | 旧 24 条设计交接任务与旧 workflow；只读 |
| `ui-variants/` | 旧 01/02/03 仍在原目录（浏览器占用未能移动）；只读，不再扩展 |

## 规则

- 新 UI 工作只从 `final/` 和根 `workflow/ui-platform-v2.yaml` 开始。
- 不在 `final/` 里新增第二套任务清单；任务唯一入口是 `workflow/ui-platform-v2-tasks.json`。
- 归档材料不再更新；如与 `docs/00-canon/` 冲突，以 canon 为准。
