# -*- coding: utf-8 -*-
import sys, pathlib, difflib
sys.path.insert(0, str(pathlib.Path("prototype/board/tools").resolve()))
import board_gate as g

orig = g.SHELL_ORIG.read_text(encoding="utf-8")
out = g.OUT_HTML.read_text(encoding="utf-8")
t = g.normalize_structure(orig)
o = g.normalize_structure(out)
sm = difflib.SequenceMatcher(None, t, o, autojunk=False)
ops = [op for op in sm.get_opcodes() if op[0] != "equal"]
groups = [[] for _ in range(3)]
for idx, op in enumerate(ops):
    groups[min(2, idx * 3 // len(ops))].append(op)

work = t
for gi, grp in enumerate(groups):
    i1, i2 = grp[0][1], grp[-1][2]
    j1, j2 = grp[0][3], grp[-1][4]
    old = " ".join(t[i1:i2].split()).strip()
    new = " ".join(o[j1:j2].split()).strip()
    print(f"G{gi+1}: old starts={old[:20]!r} ends={old[-20:]!r}")
    print(f"      new starts={new[:20]!r} ends={new[-20:]!r}")
    print(f"      old in work: {old in work}; count={work.count(old)}")
    if old in work:
        work = work.replace(old, new, 1)

print("work==o:", work == o, "len", len(work), len(o))
if work != o:
    sm2 = difflib.SequenceMatcher(None, work, o, autojunk=False)
    for tag, i1, i2, j1, j2 in sm2.get_opcodes():
        if tag != "equal":
            print("FIRST DIFF", tag, "work[", i1, ":", i2, "]=", repr(work[max(0,i1-40):i2+40]))
            print("             o[", j1, ":", j2, "]=", repr(o[max(0,j1-40):j2+40]))
            break
