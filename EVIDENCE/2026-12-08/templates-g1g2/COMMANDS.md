# templates G1/G2/G3 取证可复现命令 · 2026-12-08

工作目录：`C:\Users\Administrator\Desktop\automation\repos\autotask`（Windows PowerShell 7.6.4，python 3.13，node v22.23.2，headless Chrome `C:\Program Files\Google\Chrome\Application\chrome.exe`）。

所有命令只读仓库、只写本证据目录与 `design/final/contract/` 下两份新契约；未改 `tools/`、`app/`、`docs/board/`、`STATE.json`、`HANDOFF.md`、`STATUS.md`、`docs/00-canon/`，无任何 git 写操作。

## 1. G1 HTML IR 快照（390×844 dark，4 态）

单条可直接复制执行（normal）：

```powershell
node tools/ui-ir/extract-html.js --contract design/final/contract/templates.contract.json --url "file:///C:/Users/Administrator/Desktop/automation/repos/autotask/design/final/autotask-ui-final-v2.html?screen=templates&state=normal&theme=dark&w=390&dev=0" --width 390 --height 844 --state normal --fixture packData-3packs --theme dark --out EVIDENCE/2026-12-08/templates-g1g2/ir/html-templates-normal-390x844-dark.json
```

四态批量（normal / empty / loading / long）：

```powershell
$states = @(
  @{s='normal'; f='packData-3packs'},
  @{s='empty';  f='packData-3packs'},
  @{s='loading';f='packData-3packs'},
  @{s='long';   f='long-block-40rows'}
)
foreach ($x in $states) {
  $url = "file:///C:/Users/Administrator/Desktop/automation/repos/autotask/design/final/autotask-ui-final-v2.html?screen=templates&state=$($x.s)&theme=dark&w=390&dev=0"
  $out = "EVIDENCE/2026-12-08/templates-g1g2/ir/html-templates-$($x.s)-390x844-dark.json"
  node tools/ui-ir/extract-html.js --contract design/final/contract/templates.contract.json --url $url --width 390 --height 844 --state $($x.s) --fixture $($x.f) --theme dark --out $out
}
```

> 说明：`extract-html.js` 等待 3000ms 后抓帧；IR 内字段为 `route / screenState / dataFixture / theme / viewport{w,h,unit} / source / generatedAt`，即任务要求的 state/fixture/theme/viewport 元数据（工具字段名 screenState/dataFixture）。`--fixture` 仅盖元数据，不驱动原型数据；templates 数据是静态 3 包。

## 2. 同视口截图（CDP 断言 innerWidth/innerHeight=390x844）

```powershell
foreach ($s in @('normal','empty','loading','long')) {
  $url = "file:///C:/Users/Administrator/Desktop/automation/repos/autotask/design/final/autotask-ui-final-v2.html?screen=templates&state=$s&theme=dark&w=390&dev=0"
  node tools/audit/capture-html-viewport.js --url $url --width 390 --height 844 --wait 3000 --out "EVIDENCE/2026-12-08/templates-g1g2/screenshots/html-templates-$s-390x844-dark.png"
}
```

## 3. G3 绑定账校验（脚本自动发现全部 *.contract.json，无需改脚本）

```powershell
python tools/ui-ir/bind_anchors.py --check
python tools/ui-ir/bind_anchors.py --check --json > EVIDENCE/2026-12-08/templates-g1g2/bind-check.json
```

## 4. 核心治理门禁

```powershell
python scripts/governance/check_core.py --json > EVIDENCE/2026-12-08/templates-g1g2/check-core.json
```

## 5. JSON 可解析 + 锚点一致性

```powershell
python -c "import json; c=json.load(open('design/final/contract/templates.contract.json',encoding='utf-8')); b=json.load(open('design/final/contract/templates.bindings.json',encoding='utf-8')); ci=[a['id'] for a in c['order']]; bi=[a['id'] for a in b['anchors']]; print(len(ci),len(bi),ci==bi)"
```

预期输出：`12 12 True`。
