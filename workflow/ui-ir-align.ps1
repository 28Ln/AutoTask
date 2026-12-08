param(
    [string]$Screen = 'home',
    [ValidateSet('normal', 'empty', 'loading', 'error', 'denied', 'long')]
    [string]$State = 'empty',
    [string]$Fixture = '0-tasks',
    [int]$Width = 390,
    [int]$Height = 844,
    [ValidateSet('dark', 'light')]
    [string]$Theme = 'dark',
    [string]$Url = '',
    [string]$AndroidState = 'normal',
    [string]$AndroidFixture = '0-tasks',
    [string]$AndroidDump = '',
    [string]$OutDir = '',
    [switch]$Strict
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$contractPath = Join-Path 'design/final/contract' "$Screen.contract.json"
if (-not (Test-Path -LiteralPath $contractPath)) {
    throw "contract not found: $contractPath"
}
$contract = Get-Content -Raw -LiteralPath $contractPath -Encoding UTF8 | ConvertFrom-Json
$yOrigin = if ($contract.compare -and $contract.compare.yOriginSection) { [string]$contract.compare.yOriginSection } else { 'brand' }
if (-not (Test-Path -LiteralPath 'tools/ui-ir/extract-html.js')) {
    throw 'tools/ui-ir/extract-html.js not found'
}
if (-not (Test-Path -LiteralPath 'tools/ui-ir/extract-android.js')) {
    throw 'tools/ui-ir/extract-android.js not found'
}
if (-not (Test-Path -LiteralPath 'tools/ui-ir/diff-ir.js')) {
    throw 'tools/ui-ir/diff-ir.js not found'
}

if (-not $OutDir) {
    $OutDir = "docs/audit/evidence/1to1/2026-12-04/gate-$Screen-$State-$Width"
}
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

if (-not $Url) {
    $htmlPath = (Resolve-Path 'design/final/autotask-ui-final-v2.html').Path
    $htmlUri = ([System.Uri]$htmlPath).AbsoluteUri
    $Url = "$htmlUri`?screen=$Screen&state=$State&theme=$Theme&w=$Width&dev=0"
}

$failures = New-Object System.Collections.Generic.List[string]
$warnings = New-Object System.Collections.Generic.List[string]

Write-Output "== UI IR gate =="
Write-Output "screen=$Screen state=$State fixture=$Fixture viewport=${Width}x${Height} theme=$Theme"
Write-Output "out=$OutDir"

# 1. Static contract
$contractOut = Join-Path $OutDir 'contract.json'
& node tools/audit/check-ui-contract.js --contract $contractPath --out $contractOut
if ($LASTEXITCODE -ne 0) {
    $failures.Add('check-ui-contract failed') | Out-Null
}

# 2. HTML IR
$htmlIr = Join-Path $OutDir "html-$Screen-$State-$Width.json"
& node tools/ui-ir/extract-html.js `
    --contract $contractPath `
    --url $Url `
    --width $Width --height $Height `
    --state $State --fixture $Fixture --theme $Theme `
    --out $htmlIr
if ($LASTEXITCODE -ne 0) { throw 'extract-html failed' }

# 3. Android IR (runtime dump when supplied; otherwise static XML with explicit unknown runtime)
$androidIr = Join-Path $OutDir "android-$Screen-$AndroidState-$AndroidFixture-$Width.json"
if ($AndroidDump) {
    if (-not (Test-Path -LiteralPath $AndroidDump)) { throw "android dump not found: $AndroidDump" }
    & node tools/ui-ir/extract-android-runtime.js `
        --contract $contractPath `
        --dump $AndroidDump `
        --state $AndroidState --fixture $AndroidFixture --theme $Theme `
        --out $androidIr
} else {
    & node tools/ui-ir/extract-android.js `
        --contract $contractPath `
        --state $AndroidState --fixture $AndroidFixture --theme $Theme `
        --out $androidIr
}
if ($LASTEXITCODE -ne 0) { throw 'extract-android failed' }

# 4. Diff
$diffOut = Join-Path $OutDir "diff-$Screen-$State-vs-$AndroidState.json"
& node tools/ui-ir/diff-ir.js --html $htmlIr --android $androidIr --y-origin $yOrigin --out $diffOut
if ($LASTEXITCODE -ne 0) { throw 'diff-ir failed' }

$diff = Get-Content -Raw -LiteralPath $diffOut -Encoding UTF8 | ConvertFrom-Json
$missing = @($diff.summary.missingSections)
$touchHtml = [int]$diff.summary.touchFailures.html
$touchAndroid = [int]$diff.summary.touchFailures.android
$textMismatch = [int]$diff.summary.textMismatchSections
$fontMismatch = [int]$diff.summary.fontMismatchSections
$geometryMismatch = @($diff.summary.geometryMismatchSections)
$geometryUnavailable = @($diff.summary.geometryUnavailableSections)

Write-Output ""
Write-Output "== result =="
Write-Output "comparable=$($diff.comparable)"
Write-Output "missingSections=$($missing.Count)"
Write-Output "touchFailures html=$touchHtml android=$touchAndroid"
Write-Output "textMismatchSections=$textMismatch fontMismatchSections=$fontMismatch"
Write-Output "geometryMismatch=$($geometryMismatch.Count) geometryUnavailable=$($geometryUnavailable.Count)"
if (-not $diff.comparable) {
    $reasons = @($diff.comparability.reasons) -join '; '
    Write-Output "not-comparable: $reasons"
    $failures.Add("not comparable: $reasons") | Out-Null
}
if ($missing.Count -gt 0) {
    $failures.Add("missing sections: $($missing -join ', ')") | Out-Null
}
if ($touchHtml -gt 0 -or $touchAndroid -gt 0) {
    $failures.Add("touch failures: html=$touchHtml android=$touchAndroid") | Out-Null
}
if ($textMismatch -gt 0 -or $fontMismatch -gt 0) {
    $warnings.Add("text/font mismatch sections: text=$textMismatch font=$fontMismatch") | Out-Null
}
if ($geometryMismatch.Count -gt 0) {
    $failures.Add("geometry mismatch sections: $($geometryMismatch -join ', ')") | Out-Null
}
if ($geometryUnavailable.Count -gt 0) {
    $warnings.Add("geometry unavailable sections: $($geometryUnavailable -join ', ')") | Out-Null
}

foreach ($w in $warnings) { Write-Output "WARN $w" }
foreach ($f in $failures) { Write-Output "FAIL $f" }
Write-Output "artifacts: $OutDir"

if ($failures.Count -gt 0) { exit 1 }
if ($Strict -and $warnings.Count -gt 0) { exit 1 }
Write-Output "GATE PASS"
exit 0
