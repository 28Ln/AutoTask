# -*- coding: utf-8 -*-
"""AutoTask 第六本账 · 变更脉搏采集器（近 7 天）。

复用自 sleepware/03-BOARD/collect_git_pulse.py，按 AutoTask 仓库适配：
  1. 模块规则替换为 AutoTask 多模块 Android/Kotlin 仓库的真实目录；
  2. 方向分类严格按任务约定：feat/fix/docs/test/chore/refactor/perf
     -> 功能/修复/文档/测试/维护，未识别前缀归 other 并在 summary 单列；
  3. 保留参考样例字段（window_days / dirty），同时补齐任务要求的
     window / uncommitted 别名；
  4. 新增 origin 块（本地 remote-tracking 引用口径，不执行 fetch）、
     各分支 upstream ahead/behind、当前分支相对 main 的计数；
  5. 修复参考实现的一个解析瑕疵：`docs: 无括号主题` 中 head 带尾冒号
     会被误判为 other，本版先 rstrip(":") 再匹配；
  6. 所有 git 调用强制 -c core.quotePath=false，避免中文/特殊字符路径
     被 C 风格转义后错分模块。

只读仓库：仅使用 git log / status / rev-list / branch / for-each-ref /
rev-parse / config，不做 add/commit/checkout/reset/fetch。

Usage:
    python collect_git_pulse.py --repo "C:\\Users\\Administrator\\Desktop\\automation\\repos\\autotask" --days 7 --out pulse.json
"""
from __future__ import annotations

import argparse
import json
import re
import subprocess
from datetime import datetime
from pathlib import Path
from typing import Iterable

# ---------------------------------------------------------------------------
# AutoTask 模块规则：按顺序首条命中（前缀边界 = 目录分隔符）。
# 依据仓库实际顶层目录与 docs/00-canon、docs/governance、tools/* 等子目录。
# ---------------------------------------------------------------------------
DEFAULT_MODULE_RULES = [
    # 治理 / 项目真值（必须先于泛 docs）
    ("docs/00-canon", "项目真值"),
    ("docs/governance", "治理文档"),
    ("docs/archive", "文档归档"),
    ("docs/audit", "审计文档"),
    ("docs/exports", "文档导出"),
    ("docs", "文档"),
    ("EVIDENCE", "证据"),
    ("TASKS", "任务卡"),
    ("workflow", "工作流"),
    ("registry", "注册清单"),
    ("manifests", "清单"),
    ("scripts/governance", "治理脚本"),
    ("scripts", "脚本"),
    ("tools/governance", "治理工具"),
    ("tools/audit", "审计工具"),
    ("tools/ui-ir", "UI工具"),
    ("tools", "工具"),
    # 业务模块
    ("tasker-engine", "任务引擎"),
    ("ui-automator", "UI自动化"),
    ("coroutine-ui-automator", "UI自动化"),
    ("assists-opcv", "辅助套件"),
    ("assists-mp", "辅助套件"),
    ("assists-log", "辅助套件"),
    ("assists", "辅助套件"),
    ("shared-library", "共享库"),
    ("hidden-apis", "隐藏API"),
    ("app", "应用"),
    ("design", "设计"),
    # 构建 / CI
    (".github", "CI"),
    ("gradle", "构建配置"),
    ("build", "构建产物"),
]

# 提交方向 -> 六视图看板五桶（other 为兜底）。
# refactor/perf 在本项目口径下并入“维护”，原始前缀保留在 commit.type。
DIRECTION_MAP = {
    "feat": "功能",
    "fix": "修复",
    "docs": "文档",
    "test": "测试",
    "tests": "测试",  # 兼容复数写法
    "chore": "维护",
    "refactor": "维护",
    "perf": "维护",
}

DIRECTION_ORDER = ["功能", "修复", "文档", "测试", "维护", "其他"]


def run_git(repo: Path, *args: str) -> str:
    result = subprocess.run(
        ["git", "-c", "core.quotePath=false", *args],
        cwd=repo,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    if result.returncode != 0:
        raise RuntimeError(result.stderr.strip() or f"git {' '.join(args)} failed")
    return result.stdout.strip()


def module_for(path: str, rules: Iterable[tuple[str, str]]) -> str:
    normalized = path.replace("\\", "/").strip()
    # 根目录散文件（AGENTS.md / STATE.json / HANDOFF.md 等）
    if "/" not in normalized:
        return "根目录"
    for prefix, label in rules:
        if normalized == prefix or normalized.startswith(prefix + "/") or (
            prefix.endswith("-") and normalized.startswith(prefix)
        ):
            return label
    return "其他"


PREFIX_RE = re.compile(r"^\s*([A-Za-z][A-Za-z0-9-]*)\s*[:(]")


def direction_for(subject: str) -> tuple[str, str, str]:
    """返回 (看板方向, scope, 原始前缀)。

    前缀取行首第一个 ``type:`` 或 ``type(scope):`` 中的 type；
    无括号的 ``docs: 主题`` 也能正确识别（参考实现的尾冒号 bug 在此修复）。
    """
    match = PREFIX_RE.match(subject)
    raw = match.group(1).lower() if match else ""
    direction = DIRECTION_MAP.get(raw, "其他")
    scope = ""
    if "(" in subject:
        _, _, rest = subject.partition("(")
        scope = rest.split(")", 1)[0].strip()
    return direction, scope, raw


def parse_branches(repo: Path, main_branch: str) -> tuple[list[dict], str]:
    current = run_git(repo, "branch", "--show-current") or "DETACHED"
    raw = run_git(
        repo,
        "for-each-ref",
        "--format=%(refname:short)|%(objectname:short)|%(committerdate:short)|%(subject)|%(upstream:short)",
        "refs/heads",
    )
    branches = []
    for line in raw.splitlines():
        if not line.strip():
            continue
        parts = line.split("|", 4)
        if len(parts) < 5:
            continue
        name, sha, date, subject, upstream = parts
        # 相对本地 main 的 ahead/behind（main...name 左=main 独有=behind，右=name 独有=ahead）
        ahead = behind = 0
        counts = run_git(repo, "rev-list", "--left-right", "--count", f"{main_branch}...{name}")
        values = counts.split()
        if len(values) == 2:
            behind, ahead = int(values[0]), int(values[1])
        # 相对各自 upstream 的 ahead/behind（无 upstream 则 null）
        up_ahead = up_behind = None
        if upstream:
            try:
                up_counts = run_git(
                    repo, "rev-list", "--left-right", "--count", f"{upstream}...{name}"
                ).split()
                if len(up_counts) == 2:
                    up_behind, up_ahead = int(up_counts[0]), int(up_counts[1])
            except RuntimeError:
                up_ahead = up_behind = None
        branches.append(
            {
                "name": name,
                "sha": sha,
                "date": date,
                "subject": subject,
                "ahead": ahead,
                "behind": behind,
                "upstream": upstream or "",
                "upstream_ahead": up_ahead,
                "upstream_behind": up_behind,
                "current": name == current,
            }
        )
    branches.sort(key=lambda b: (not b["current"], b["name"] != main_branch, b["name"]))
    return branches, current


def parse_commits(repo: Path, days: int, rules: Iterable[tuple[str, str]]) -> list[dict]:
    raw = run_git(
        repo,
        "log",
        f"--since={days} days ago",
        "--date=short",
        "--pretty=format:%h|%ad|%an|%s",
    )
    commits = []
    for line in raw.splitlines():
        if not line.strip():
            continue
        parts = line.split("|", 3)
        if len(parts) < 4:
            continue
        sha, date, author, subject = parts
        files_raw = run_git(repo, "diff-tree", "--no-commit-id", "--name-only", "-r", sha)
        files = [f for f in files_raw.splitlines() if f.strip()]
        modules = sorted({module_for(f, rules) for f in files})
        direction, scope, raw_type = direction_for(subject)
        commits.append(
            {
                "sha": sha,
                "date": date,
                "author": author,
                "subject": subject,
                "type": raw_type,
                "direction": direction,
                "scope": scope,
                "modules": modules,
                "files": len(files),
            }
        )
    return commits


def parse_dirty(repo: Path, rules: Iterable[tuple[str, str]]) -> list[dict]:
    raw = run_git(repo, "status", "--porcelain=v1")
    dirty = []
    for line in raw.splitlines():
        if len(line) < 3:
            continue
        xy = line[:2]
        status = xy.strip() or "?"
        path = line[2:].strip()
        # 重命名条目形如 "old -> new"，取新路径做模块归类
        if " -> " in path:
            path = path.split(" -> ", 1)[1].strip()
        # X 列非空格/非 ? 表示已进入暂存区（M/A/D/R/C）
        staged = xy[0] not in (" ", "?")
        dirty.append(
            {
                "status": status,
                "xy": xy,
                "staged": staged,
                "path": path,
                "module": module_for(path, rules),
            }
        )
    return dirty


def parse_origin(repo: Path, main_branch: str, current: str) -> dict:
    """origin 可达性口径：只看本地 remote-tracking 引用，不 fetch。"""
    url = ""
    try:
        url = run_git(repo, "config", "--get", "remote.origin.url")
    except RuntimeError:
        url = ""

    ref_present = True
    try:
        run_git(repo, "rev-parse", "--verify", "origin/main")
    except RuntimeError:
        ref_present = False

    def rev_count(left: str, right: str):
        try:
            return int(run_git(repo, "rev-list", "--count", f"{left}..{right}").strip())
        except RuntimeError:
            return None

    block = {
        "remote": "origin",
        "url": url,
        "remote_tracking_ref": "origin/main",
        "ref_present_locally": ref_present,
        # main..origin/main：origin/main 有而本地 main 没有（本地落后）
        "main_behind_origin_main": (
            rev_count(main_branch, "origin/main") if ref_present else None
        ),
        # origin/main..main：本地 main 有而 origin/main 没有（本地领先）
        "main_ahead_of_origin_main": (
            rev_count("origin/main", main_branch) if ref_present else None
        ),
        "current_upstream": None,
        "current_upstream_ahead": None,
        "current_upstream_behind": None,
        "note": (
            "未执行 git fetch；ahead/behind 仅基于本地 remote-tracking 引用，"
            "不代表远端实时状态。若 origin/main 本地引用缺失则对应字段为 null。"
        ),
    }
    try:
        upstream = run_git(repo, "rev-parse", "--abbrev-ref", "--symbolic-full-name", "@{u}")
        block["current_upstream"] = upstream
        lr = run_git(repo, "rev-list", "--left-right", "--count", f"{upstream}...HEAD").split()
        if len(lr) == 2:
            block["current_upstream_behind"] = int(lr[0])
            block["current_upstream_ahead"] = int(lr[1])
    except RuntimeError:
        block["current_upstream"] = None
    return block


def counts(items: Iterable[str]) -> dict[str, int]:
    result: dict[str, int] = {}
    for item in items:
        result[item] = result.get(item, 0) + 1
    return dict(sorted(result.items(), key=lambda kv: (-kv[1], kv[0])))


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", default=".")
    parser.add_argument("--days", type=int, default=7)
    parser.add_argument("--out", default="pulse.json")
    parser.add_argument("--main", default="main")
    args = parser.parse_args()

    repo = Path(args.repo).resolve()
    generated_at = datetime.now().astimezone()
    offset = generated_at.utcoffset()
    offset_min = int(offset.total_seconds()) // 60 if offset else 0
    tz_label = f"UTC{offset_min // 60:+03d}:{abs(offset_min) % 60:02d}"

    branches, current = parse_branches(repo, args.main)
    commits = parse_commits(repo, args.days, DEFAULT_MODULE_RULES)
    dirty = parse_dirty(repo, DEFAULT_MODULE_RULES)
    origin = parse_origin(repo, args.main, current)

    current_branch = next((b for b in branches if b["current"]), None)
    directions = counts(c["direction"] for c in commits)
    # 保证五桶 + other 都出现（无提交时为 0）
    for bucket in DIRECTION_ORDER:
        directions.setdefault(bucket, 0)
    directions = {k: directions[k] for k in DIRECTION_ORDER if k in directions}

    raw_prefixes = counts(c["type"] or "(none)" for c in commits)
    other_prefixes = counts(
        c["type"] or "(none)" for c in commits if c["direction"] == "其他"
    )

    payload = {
        "generated_at": generated_at.isoformat(timespec="seconds"),
        "repo": repo.name,
        "window": {
            "days": args.days,
            "since_arg": f"{args.days} days ago",
            "generated_at": generated_at.isoformat(timespec="seconds"),
            "timezone": tz_label,
        },
        "window_days": args.days,  # 兼容参考样例字段名
        "branch_current": current,
        "branches": branches,
        "commits": commits,
        "uncommitted": dirty,
        "dirty": dirty,  # 兼容参考样例字段名
        "origin": origin,
        "summary": {
            "commits": len(commits),
            "branches": len(branches),
            "uncommitted": len(dirty),
            "dirty": len(dirty),
            "directions": directions,
            "raw_prefixes": raw_prefixes,
            "other_prefixes": other_prefixes,
            "modules": counts(m for c in commits for m in c["modules"]),
            "daily": dict(sorted(counts(c["date"] for c in commits).items())),
            "uncommitted_status": counts(d["status"] for d in dirty),
            "uncommitted_staged": sum(1 for d in dirty if d["staged"]),
            "uncommitted_not_staged": sum(1 for d in dirty if not d["staged"]),
            "uncommitted_modules": counts(d["module"] for d in dirty),
            "current_branch_vs_main": (
                {
                    "branch": current,
                    "ahead": current_branch["ahead"] if current_branch else None,
                    "behind": current_branch["behind"] if current_branch else None,
                }
                if current_branch
                else None
            ),
        },
    }
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(
        f"wrote {out} · commits {len(commits)} · branches {len(branches)} · "
        f"uncommitted {len(dirty)}"
    )


if __name__ == "__main__":
    main()
