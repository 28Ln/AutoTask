#!/usr/bin/env python3
"""One-time import of the 2026-11-27 audit workbook into docs/00-canon/LEDGER.md.

After this import, LEDGER.md is the source of truth. Do not rerun this script
unless you intentionally want to regenerate the ledger from the archived workbook.
"""
from pathlib import Path
from openpyxl import load_workbook

ROOT = Path(__file__).resolve().parents[1]
XLSX_CANDIDATES = [
    ROOT / "docs" / "exports" / "AutoTask-进展与技术债务-2026-11-27.xlsx",
    ROOT / "AutoTask-进展与技术债务-2026-11-27.xlsx",
]
OUT = ROOT / "docs" / "00-canon" / "LEDGER.md"


def cell(value):
    if value is None:
        return "—"
    text = str(value).replace("|", "\\|").replace("\n", "<br>")
    return text.strip()


def table(headers, rows):
    lines = ["| " + " | ".join(headers) + " |"]
    lines.append("|" + "|".join(["---"] * len(headers)) + "|")
    for row in rows:
        lines.append("| " + " | ".join(cell(v) for v in row) + " |")
    return "\n".join(lines)


xlsx = next((p for p in XLSX_CANDIDATES if p.exists()), None)
if xlsx is None:
    raise SystemExit("audit workbook not found")

wb = load_workbook(xlsx, data_only=True)
active = [r for r in wb["03 技术债务"].iter_rows(values_only=True)][4:]
closed = [r for r in wb["04 已关闭债务"].iter_rows(values_only=True)][4:]

body = f"""# AutoTask Ledger

> 唯一技术债务与架构决策台账。只允许 `ledger-keeper` 追加/关闭条目。
> 历史审计工作簿已归档到 `docs/exports/`，只作证据，不再作为台账源。
> 最后导入：2026-11-27 审计快照；当前活跃债务 **{sum(1 for r in active if r[0])}** 条，已关闭 **{sum(1 for r in closed if r[0])}** 条。

## 1. 架构决策（ADR）

| ID | 决策 | 状态 | 理由 |
|---|---|---|---|
| ADR-001 | AutoTask 是平台级自动化应用，不是交易信号执行器 | 已确认 | 用户明确纠偏；事件合约只是模板包之一；`examples.xtsks` 有非交易示例 |
| ADR-002 | UI 采用“新壳 + EntryRouter + `ui_platform_v2`”，旧 5 tab 保留回滚 | 已确认 | 全量改造但可回退；避免在旧 `MainActivity` 里双壳纠缠 |
| ADR-003 | 沿用 Material3 Views，不做全量 Compose 迁移 | 已确认 | 现有栈是 AppCompat + Material + DataBinding + ViewPager2；迁移收益不足 |
| ADR-004 | UI 任务不改 `tasker-engine`、`.xtsk` 格式、交易风控 | 已确认 | UI 与引擎解耦；引擎问题单独立项 |
| ADR-005 | `docs/00-canon/` 是唯一事实源；根目录旧报告/表格只作证据 | 已确认 | 避免蓝图/真值/台账/进度多份互相矛盾 |
| ADR-006 | AI-native：不写人日，按 Gate/READY/evidence 推进 | 已确认 | 项目全交 AI；人工排期不是有效约束 |

## 2. 活跃技术债务（{sum(1 for r in active if r[0])} 条）

{table(["ID", "类别", "等级", "债务条目", "证据", "触发/影响", "建议动作", "状态"], active)}

## 3. 已关闭债务（{sum(1 for r in closed if r[0])} 条）

{table(["上轮编号", "债务/缺陷", "关闭方式", "验证证据", "结论"], closed)}

## 4. 台账规则

1. **新增债务**：必须带 ID、等级、证据（file:line/命令）、影响、建议动作；没有证据不立项。
2. **关闭债务**：必须写验证命令/输出；只改注释不算关闭。
3. **等级**：P0 = 错误执行/资金损失/崩溃/数据损坏；P1 = 关键路径中断或无验证；P2 = 维护/体验成本。
4. **历史分**：`docs/archive/2026-11-audit/AUDIT_REPORT.md` 中的评分已过期，只作背景，不得作为当前结论。
5. **唯一性**：不得新建第二份债务表；需要表格视图时从本文件导出到 `docs/exports/`，并标记“生成物”。
"""
OUT.write_text(body, encoding="utf-8")
print(f"written {OUT} active={len(active)} closed={len(closed)}")
