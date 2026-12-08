# -*- coding: utf-8 -*-
import sys, pathlib, difflib, hashlib
sys.path.insert(0, str(pathlib.Path("prototype/board/tools").resolve()))
import board_gate as g

orig = g.SHELL_ORIG.read_text(encoding="utf-8")
out = g.OUT_HTML.read_text(encoding="utf-8")
t = g.normalize_structure(orig)
o = g.normalize_structure(out)
print("t_norm len", len(t), "sha", hashlib.sha256(t.encode()).hexdigest().upper())
print("o_norm len", len(o), "sha", hashlib.sha256(o.encode()).hexdigest().upper())
print("equal:", t == o)

sm = difflib.SequenceMatcher(None, t, o, autojunk=False)
ops = [op for op in sm.get_opcodes() if op[0] != "equal"]
print("non-equal opcodes:", len(ops))
for k, op in enumerate(ops):
    tag, i1, i2, j1, j2 = op
    print(f"  [{k}] {tag} t[{i1}:{i2}] o[{j1}:{j2}] OLD={t[i1:i2][:70]!r} NEW={o[j1:j2][:70]!r}")

# 聚成 3 组（按 opcode 序号三等分），每组取跨首末的连续 span
groups = [[] for _ in range(3)]
for idx, op in enumerate(ops):
    groups[min(2, idx * 3 // len(ops))].append(op)
print("\n=== 3 groups ===")
for gi, grp in enumerate(groups):
    i1 = grp[0][1]; i2 = grp[-1][2]; j1 = grp[0][3]; j2 = grp[-1][4]
    old = t[i1:i2]; new = o[j1:j2]
    print(f"G{gi+1}: t[{i1}:{i2}] len={len(old)}  o[{j1}:{j2}] len={len(new)}")
    print("   OLD head:", old[:90])
    print("   NEW head:", new[:90])
    print("   OLD has -->:", "-->" in old, " NEW has -->:", "-->" in new)
    print("   OLD has newline:", "\n" in old)
