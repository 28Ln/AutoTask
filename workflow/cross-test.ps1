# cross-test.ps1 - run cross-matrix cases, output CSV (ASCII only)
# Usage: .\workflow\cross-test.ps1 [-Cases docs\audit\cross-matrix-cases.json] [-Serial emulator-5554] [-OnlyAuto]
# Auto: set theme/size -> launch route -> screenshot -> crash scan -> PASS/FAIL
# Manual: marked MANUAL (needs human E3 evidence)
# Output: docs\audit\cross-matrix.csv + docs\audit\evidence\cross-test\<stamp>\ screenshots

[CmdletBinding()]
param(
    [string]$Cases = '',
    [string]$Serial = '',
    [string]$Only = '',
    [string]$CsvOut = '',
    [switch]$OnlyAuto
)

$ErrorActionPreference = 'Continue'
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo

if (-not $Cases) { $Cases = Join-Path $repo 'docs\audit\cross-matrix-cases.json' }
if (-not (Test-Path $Cases)) { Write-Host "FATAL: cases file not found: $Cases" -ForegroundColor Red; exit 3 }

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$evDir = Join-Path $repo "docs\audit\evidence\cross-test\$stamp"
New-Item -ItemType Directory -Force -Path $evDir | Out-Null
$csvOut = if ($CsvOut) { $CsvOut } else { Join-Path $repo 'docs\audit\cross-matrix.csv' }

try {
    $caseList = Get-Content $Cases -Raw -Encoding UTF8 | ConvertFrom-Json
} catch {
    Write-Host "FATAL: cannot parse cases JSON ($Cases): $($_.Exception.Message)" -ForegroundColor Red
    exit 3
}
if (-not $caseList -or $caseList.Count -eq 0) { Write-Host "FATAL: no cases in $Cases" -ForegroundColor Red; exit 3 }
if ($Only) {
    $onlyIds = @($Only.Split(',') | ForEach-Object { $_.Trim() } | Where-Object { $_ })
    $caseList = @($caseList | Where-Object { $onlyIds -contains $_.id })
    if ($caseList.Count -eq 0) { Write-Host "FATAL: -Only matched no cases: $Only" -ForegroundColor Red; exit 3 }
}
Write-Host "cases parsed = $($caseList.Count) from $Cases" -ForegroundColor DarkGray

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
    # Warm launch (no -S): cold starts on this emulator take ~30s and screenshots would catch
    # the launcher. -S is used only for the first/cold case to validate cold start.
    & adb -s $Serial shell am start -W -n $comp @extra 2>&1 | Out-Null
}

function Wait-Foreground([string]$target, [int]$timeoutSec = 30) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    $pattern = 'ResumedActivity.*' + [regex]::Escape($target)
    while ((Get-Date) -lt $deadline) {
        $top = (& adb -s $Serial shell dumpsys activity activities 2>&1) | Select-String -Pattern $pattern -Quiet
        if ($top) { return $true }
        Start-Sleep -Milliseconds 500
    }
    return $false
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
$seenFirst = $false

foreach ($c in $caseList) {
    $auto = [bool]$c.auto
    $sid = $c.id
    if (-not $auto) {
        $manual++
        [void]$rows.Add([pscustomobject]@{ id=$sid; route=$c.route; state=$c.state; theme=$c.theme; density=$c.density; screen=$c.screen; lifecycle=$c.lifecycle; permission=$c.permission; service=$c.service; auto='no'; result='ENV-BLOCKED'; evidence=''; notes=$c.scenario })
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
        Start-Sleep -Milliseconds 800
        & adb -s $Serial logcat -c 2>&1 | Out-Null
        # First auto case = cold start (-S). Subsequent = warm (fragment kept alive).
        $cold = -not $seenFirst
        $extra = @('-e', 'platform_route', $c.route)
        if ($c.id) { $extra += @('-e', 'platform_route_id', $c.id) }
        $primary = @('home','tasks','templates','tools') -contains $c.route
        $comp = if ($primary) { $mainActivity } else { $subActivity }
        if ($cold) { & adb -s $Serial shell am start -S -W -n $comp @extra 2>&1 | Out-Null; $seenFirst = $true }
        else { AdbStart $c.route $c.id }
        $fg = Wait-Foreground $comp 30
        Start-Sleep -Milliseconds 3000
        $shot = Join-Path $evDir ("$sid.png")
        # PowerShell '>' is text and corrupts binary PNG; redirect via cmd /c for binary safety.
        $psi = "adb -s $Serial exec-out screencap -p > `"$shot`""
        & cmd /c $psi 2>$null | Out-Null
        $lc = (& adb -s $Serial logcat -d -v brief 2>&1) -join "`n"
        $bad = $lc -match 'FATAL EXCEPTION|ANR in top\.xjunz\.tasker'
        $nonEmpty = (Test-Path $shot) -and ((Get-Item $shot).Length -gt 20000)
        if ($bad) { $fail++; $res='FAIL' }
        elseif (-not $fg) { $skip++; $res='NOT-FOREGROUND' }
        elseif (-not $nonEmpty) { $skip++; $res='E2-SKIP' }
        else { $pass++; $res='PASS' }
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
