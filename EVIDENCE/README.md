# EVIDENCE

证据只增不改。按日期和任务分目录：

```text
EVIDENCE/YYYY-MM-DD/<task-id>/
```

每个任务目录至少包含：

- 门禁输出：`check_core.json` 或对应检查的原始输出。
- 工作区状态：迁移前后的 `git-status.txt`。
- 审计/报告：`V2-MIGRATION-REPORT.md`；有截图或日志时按原文件名保存。

报告只进 `EVIDENCE/YYYY-MM-DD/`，不放根目录，不标 CURRENT。
