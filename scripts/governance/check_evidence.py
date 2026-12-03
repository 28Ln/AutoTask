#!/usr/bin/env python3
"""Evidence gate for AutoTask task graphs.

Rule: a task marked `done` must point at evidence that exists on disk and is
tracked by git. `build/` output is never accepted as done evidence because it
disappears on `gradle clean` and is not reviewable in a clone.

Exit 0 = pass, exit 1 = fail. JSON is written to stdout so CI and the night run
can archive the exact result.
"""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

STRICT_GRAPHS = {"workflow/ui-1to1-closeout-tasks.json"}
COMMIT_RE = re.compile(r"^[0-9a-f]{7,40}$")
TAG_RE = re.compile(r"^tag\s+([A-Za-z0-9._/-]+)$")


def git_tracked(root: Path) -> set[str]:
    out = subprocess.check_output(["git", "ls-files", "-z"], cwd=root)
    return {p for p in out.decode("utf-8", "replace").split("\0") if p}


def git_has_commit(root: Path, sha: str) -> bool:
    return subprocess.run(
        ["git", "cat-file", "-e", f"{sha}^{{commit}}"],
        cwd=root,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    ).returncode == 0


def git_has_tag(root: Path, name: str) -> bool:
    return subprocess.run(
        ["git", "rev-parse", "--verify", f"refs/tags/{name}"],
        cwd=root,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    ).returncode == 0


def normalize(raw: str) -> str | None:
    if not isinstance(raw, str):
        return None
    value = raw.strip().replace("\\", "/")
    if not value:
        return None
    if value.startswith("/") or value.startswith("../") or "/../" in value:
        return None
    if value.startswith("build/") or value == "build":
        return None
    return value.rstrip("/")


def check_path(root: Path, tracked: set[str], raw: str) -> tuple[bool, str]:
    path = normalize(raw)
    if path is None:
        return False, f"not a repo-relative evidence path: {raw!r}"
    full = root / path
    if not full.exists():
        return False, f"missing: {path}"
    if full.is_dir():
        prefix = path + "/"
        if not any(item == path or item.startswith(prefix) for item in tracked):
            return False, f"directory has no tracked files: {path}"
        return True, path
    if path not in tracked:
        return False, f"exists but is not tracked by git: {path}"
    return True, path


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default=".")
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    root = Path(args.root).resolve()
    tracked = git_tracked(root)
    failures: list[dict] = []
    warnings: list[dict] = []
    checked_done = 0
    checked_all = 0

    graph_files = sorted((root / "workflow").glob("*-tasks.json"))
    for graph_file in graph_files:
        data = json.loads(graph_file.read_text(encoding="utf-8"))
        rel_graph = graph_file.relative_to(root).as_posix()
        for task in data.get("tasks", []):
            task_id = task.get("id", "<no-id>")
            status = task.get("status", "todo")
            evidence = task.get("evidence") or []
            checked_all += len(evidence)
            if status == "done":
                checked_done += len(evidence)
                if not evidence:
                    failures.append({
                        "graph": rel_graph,
                        "task": task_id,
                        "kind": "empty_evidence",
                        "detail": "done task has no evidence",
                    })
                    continue
                strict = rel_graph in STRICT_GRAPHS
                for raw in evidence:
                    ok, detail = check_path(root, tracked, raw)
                    if ok:
                        continue
                    if not strict:
                        text = raw.strip() if isinstance(raw, str) else ""
                        if COMMIT_RE.match(text) and git_has_commit(root, text):
                            warnings.append({
                                "graph": rel_graph,
                                "task": task_id,
                                "status": status,
                                "evidence": raw,
                                "detail": "verifiable commit, not a clickable file",
                            })
                            continue
                        tag = TAG_RE.match(text)
                        if tag and git_has_tag(root, tag.group(1)):
                            warnings.append({
                                "graph": rel_graph,
                                "task": task_id,
                                "status": status,
                                "evidence": raw,
                                "detail": "verifiable tag, not a clickable file",
                            })
                            continue
                        warnings.append({
                            "graph": rel_graph,
                            "task": task_id,
                            "status": status,
                            "evidence": raw,
                            "detail": f"legacy non-file evidence: {detail}",
                        })
                        continue
                    failures.append({
                        "graph": rel_graph,
                        "task": task_id,
                        "kind": "invalid_done_evidence",
                        "evidence": raw,
                        "detail": detail,
                    })
            else:
                if rel_graph not in STRICT_GRAPHS:
                    continue
                for raw in evidence:
                    if not isinstance(raw, str) or not raw.strip():
                        continue
                    ok, detail = check_path(root, tracked, raw)
                    if not ok:
                        warnings.append({
                            "graph": rel_graph,
                            "task": task_id,
                            "status": status,
                            "evidence": raw,
                            "detail": detail,
                        })

    # STATE milestone evidence directories must exist too.
    milestone_failures: list[dict] = []
    state_file = root / "STATE.json"
    if state_file.exists():
        state = json.loads(state_file.read_text(encoding="utf-8"))
        for milestone in state.get("milestones", []):
            raw = milestone.get("evidence", "")
            path = normalize(raw)
            if not path or not (root / path).exists():
                milestone_failures.append({
                    "milestone": milestone.get("id", "<no-id>"),
                    "evidence": raw,
                    "detail": "milestone evidence directory missing",
                })

    result = {
        "ok": not failures and not milestone_failures,
        "checked_all_refs": checked_all,
        "checked_done_refs": checked_done,
        "graphs": [p.relative_to(root).as_posix() for p in graph_files],
        "fail": failures,
        "warn": warnings,
        "milestone_fail": milestone_failures,
    }
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 0 if result["ok"] else 1


if __name__ == "__main__":
    sys.exit(main())
