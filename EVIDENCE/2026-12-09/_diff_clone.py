# -*- coding: utf-8 -*-
import pathlib, re, json, sys
sys.path.insert(0, str(pathlib.Path(r"C:\Users\Administrator\Desktop\automation\repos\autotask\prototype\board\tools").resolve()))
import board_gate as g
src_p = pathlib.Path(r"C:\Users\Administrator\Desktop\automation\repos\autotask\prototype\board\PROJECT-BASELINE.html")
dst_p = pathlib.Path(r"C:\Users\Administrator\AppData\Local\Temp\autotask-fresh-clone-20261209\prototype\board\PROJECT-BASELINE.html")
def load(p):
    t = p.read_text(encoding="utf-8")
    m = g.BOARD_DATA_SCRIPT_RE.search(t)
    body = m.group(0)
    body = re.sub(r"^<script\b[^>]*>", "", body)
    body = re.sub(r"</script>$", "", body)
    body = body.strip()
    body = re.sub(r"^window\.BOARD_DATA\s*=\s*", "", body)
    body = body.rstrip().rstrip(";").strip()
    return json.loads(body)
a = load(src_p); b = load(dst_p)
diffs = []
def walk(x, y, path=""):
    if type(x) != type(y):
        diffs.append((path, type(x).__name__, type(y).__name__, x, y)); return
    if isinstance(x, dict):
        for k in set(x) | set(y):
            if k not in x: diffs.append((f"{path}.{k}", "MISSING_SRC", "", None, y[k]))
            elif k not in y: diffs.append((f"{path}.{k}", "", "MISSING_DST", x[k], None))
            else: walk(x[k], y[k], f"{path}.{k}")
    elif isinstance(x, list):
        if len(x) != len(y): diffs.append((path, f"len {len(x)}", f"len {len(y)}", None, None))
        for i,(u,v) in enumerate(zip(x,y)): walk(u,v,f"{path}[{i}]")
    else:
        if x != y: diffs.append((path, "", "", x, y))
walk(a,b)
print("leaf diffs:", len(diffs))
for p,_,_,x,y in diffs[:30]:
    print(f"- {p}\n    SRC={str(x)[:160]}\n    DST={str(y)[:160]}")
