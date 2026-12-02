# Design 目录

## 唯一活跃版本

| 目录 | 用途 |
|---|---|
| `final/` | 用户已选方案 A 的最终高保真、规范、token、Android starter、预览；仓库内唯一设计基准 |

## 规则

- 只维护 `design/final/autotask-ui-final-v2.html` 这一份原型；旧 v1、旧 A/B/C 变体、打包 zip 已从工作树移除，历史保留在 git。
- Android 生产资源以 `app/src/main/res/` 为准；`design/final/android/res/` 是 starter 对照，不覆盖生产目录。
- 不新增 `final-v3`、`final-final` 或第二份原型；需要演进时直接改 v2 并更新 `PROTOTYPE_INDEX.md`。
- 设计目录不复制任务图；唯一执行入口是 `workflow/`。
- 与 `docs/00-canon/` 冲突时，以 canon 为准。
