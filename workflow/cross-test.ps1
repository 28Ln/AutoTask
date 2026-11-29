# cross-test.ps1 - run cross-matrix cases, output CSV (ASCII only)
# Usage: .\workflow\cross-test.ps1 [-Cases docs\audit\cross-matrix-cases.json] [-Serial emulator-5554] [-OnlyAuto]
# Auto: set theme/size -> launch route -> screenshot -> crash scan -> PASS/FAIL
# Manual: marked MANUAL (needs human E3 evidence)
# Output: docs\audit\cross-matrix.csv + docs\audit\evidence\cross-test\<stamp>\ screenshots

[CmdletBinding()]
param(
    [string]$Cases = '',
    [string]$Serial = '',
    [switch]$OnlyAuto
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo

if (-not $Cases) { $Cases = Join-Path $repo 'docs\audit\cross-matrix-cases.json' }
if (-not (Test-Path $Cases)) { Write-Host "FATAL: cases file not found: $Cases" -ForegroundColor Red; exit 3 }

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$evDir = Join-Path $repo "docs\audit\evidence\cross-test\$stamp"
New-Item -ItemType Directory -Force -Path $evDir | Out-Null
$csvOut = Join-Path $repo 'docs\audit\cross-matrix.csv'

$cases = Get-Content $Cases -Raw | ConvertFrom-Json

if (-not $Serial) {
    $m = (& adb devices) 2>&1 | Select-String -Pattern "^(\S+)\s+device$" | Select-Object -First 1
    if ($m) { $Serial = $m.Matches[0].Groups[1].Value } else { $Serial = '' }
}
$haveDevice = [bool]$Serial
if (-not $haveDevice) { Write-Host "No device: all auto cases -> E2-SKIP" -ForegroundColor Yellow }

$pkg = 'top.xjunz.tasker'
$subActivity = "$pkg/.ui.platform.PlatformSubpageActivity"
$mainActivity = "$pkg/.ui.platform.PlatformMainActivity"

function AdbStart([string]$route, [string]$id) {
    $extra = @('-e', 'platform_route', $route)
    if ($id) { $extra += @('-e', 'platform_route_id', $id) }
    $primary = @('home','tasks','templates','tools') -contains $route
    $comp = if ($primary) { $mainActivity } else { $subActivity }
    & adb -s $Serial shell am start -S -n $comp @extra 2>&1 | Out-Null
}

function Set-Theme([string]$theme) {
    $mode = if ($theme -eq 'dark') { 'yes' } else { 'no' }
    & adb -s $Serial shell cmd uimode night $mode 2>&1 | Out-Null
}
function Set-Size([string]$screen) {
    switch ($screen) {
        '360' { & adb -s $Serial shell wm size 1080x2340 2>&1 | Out-Null; & adb -s $Serial shell wm density 480 2>&1 | Out-Null }
        '390' { & adb -s $Serial shell wm size 1170x2532 2>&1 | Out-Null; & adb -s $Serial shell wm density 480 2>&1 | Out-Null }
        '420' { & adb -s $Serial shell wm size 1260x2724 2>&1 | Out-Null; & adb -s $Serial shell wm density 480 2>&1 | Out-Null }
        default { }
    }
}

$rows = New-Object System.Collections.ArrayList
$pass = 0; $fail = 0; $manual = 0; $skip = 0

foreach ($c in $cases) {
    $auto = [bool]$c.auto
    $sid = $c.id
    if (-not $auto) {
        $manual++
        [void]$rows.Add([pscustomobject]@{ id=$sid; route=$c.route; state=$c.state; theme=$c.theme; density=$c.density; screen=$c.screen; lifecycle=$c.lifecycle; permission=$c.permission; service=$c.service; auto='no'; result='MANUAL'; evidence=''; notes=$c.scenario })
        continue
    }
    if (-not $haveDevice) {
        $skip++
        [void]$rows.Add([pscustomobject]@{ id=$sid; route=$c.route; state=$c.state; theme=$c.theme; density=$c.density; screen=$c.screen; lifecycle=$c.lifecycle; permission=$c.permission; service=$c.service; auto='yes'; result='E2-SKIP'; evidence=''; notes='no device' })
        continue
    }
    try {
        if ($c.theme) { Set-Theme $c.theme }
        if ($c.screen) { Set-Size $c.screen }
        & adb -s $Serial logcat -c 2>&1 | Out-Null
        AdbStart $c.route $c.id
        Start-Sleep -Milliseconds 1800
        $shot = Join-Path $evDir ("$sid.png")
        & adb -s $Serial exec-out screencap -p > $shot 2>$null
        $lc = (& adb -s $Serial logcat -d -v brief 2>&1) -join "`n"
        $bad = $lc -match 'FATAL EXCEPTION|ANR in top\.xjunz\.tasker'
        $nonEmpty = (Test-Path $shot) -and ((Get-Item $shot).Length -gt 20000)
        if ($bad) { $fail++; $res='FAIL' } elseif (-not $nonEmpty) { $skip++; $res='E2-SKIP' } else { $pass++; $res='PASS' }
        [void]$rows.Add([pscustomobject]@{ id=$sid; route=$c.route; state=$c.state; theme=$c.theme; density=$c.density; screen=$c.screen; lifecycle=$c.lifecycle; permission=$c.permission; service=$c.service; auto='yes'; result=$res; evidence=(Split-Path $shot -Leaf); notes=$c.expect })
    } catch {
        $skip++
        [void]$rows.Add([pscustomobject]@{ id=$sid; route=$c.route; state=$c.state; theme=$c.theme; density=$c.density; screen=$c.screen; lifecycle=$c.lifecycle; permission=$c.permission; service=$c.service; auto='yes'; result='ERROR'; evidence=''; notes=$($_.Exception.Message) })
    }
}

if ($haveDevice) {
    & adb -s $Serial shell wm size reset 2>&1 | Out-Null
    & adb -s $Serial shell wm density reset 2>&1 | Out-Null
    & adb -s $Serial shell cmd uimode night no 2>&1 | Out-Null
    Write-Host "restored wm size/density/night to device defaults" -ForegroundColor DarkGray
}

$rows | Export-Csv -Path $csvOut -NoTypeInformation -Encoding utf8
Write-Host "`nCross-test: PASS=$pass FAIL=$fail MANUAL=$manual SKIP=$skip  (total $($rows.Count))" -ForegroundColor Cyan
Write-Host "CSV: $csvOut"
Write-Host "Evidence: $evDir"

if ($fail -gt 0) { exit 1 }
exit 0
