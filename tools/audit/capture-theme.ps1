# capture-theme.ps1 - AT-UI-018: 14 routes x light/dark current-build screenshots (ASCII only, PS 5.1)
# Usage: .\tools\audit\capture-theme.ps1 [-Serial emulator-5554] [-Size 390] [-SettleSec 9]
# Launch strategy: ONLY the exported EntryRouterActivity may be started from adb (other activities
# are android:exported="false" - correct security). EntryRouter copies the intent (incl. route extra)
# to PlatformMainActivity, which switches the tab or opens PlatformSubpageActivity.
# Subpages need ~7-8s to draw on this emulator, so we poll foreground then settle.
param(
    [string]$Serial = '',
    [string]$Size = '390',
    [int]$SettleSec = 9
)
$ErrorActionPreference = 'Continue'
$repo = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
Set-Location $repo

$pkg = 'top.xjunz.tasker'
$entry = "$pkg/.ui.EntryRouterActivity"
$routes = @('home','tasks','templates','tools','detail','editor','inbox','logs','run','settings','permissions','signal','llm','system')
$benches = @('com.ln28.android_native','com.ln28.platformcore_server','com.ln28.platformcore_server_app','com.ln28.platformcore_server_app.test','cn.ln28.eventcontract','cn.ln28.eventcontract.testpage','cn.ln28.eventcontract.testpage.test')

if (-not $Serial) {
    $m = (& adb devices 2>&1) | Select-String -Pattern "^(\S+)\s+device$" | Select-Object -First 1
    if ($m) { $Serial = $m.Matches[0].Groups[1].Value } else { $Serial = '' }
}
if (-not $Serial) { Write-Host "FATAL: no device"; exit 3 }

$outDir = Join-Path $repo 'docs/audit/evidence/theme'
New-Item -ItemType Directory -Force -Path $outDir | Out-Null
$log = Join-Path $outDir 'theme-log.csv'

# Record + restore device state
$origNight = ((& adb -s $Serial shell cmd uimode night 2>&1) -join ' ').Trim()
$origSize  = ((& adb -s $Serial shell wm size 2>&1) -join ' ').Trim()
$origDens  = ((& adb -s $Serial shell wm density 2>&1) -join ' ').Trim()
Write-Host "before: night='$origNight' size='$origSize' density='$origDens'"

function Disable-Bench { foreach ($b in $benches) { & adb -s $Serial shell pm disable-user --user 0 $b 2>&1 | Out-Null } ; & adb -s $Serial shell pm enable $pkg 2>&1 | Out-Null }
function Restore-Bench { foreach ($b in $benches) { & adb -s $Serial shell pm enable $b 2>&1 | Out-Null } }
function Wait-Foreground([int]$timeoutSec = 20) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        $top = (& adb -s $Serial shell dumpsys activity activities 2>&1) | Select-String -Pattern 'topResumedActivity.*top\.xjunz\.tasker' -Quiet
        if ($top) { return $true }
        Start-Sleep -Milliseconds 400
    }
    return $false
}

Disable-Bench

$rows = @('route,theme,foreground,bytes,result')
$pass = 0; $fail = 0
Write-Host "size=$Size settle=${SettleSec}s ; device=$Serial"

foreach ($route in $routes) {
    # detail/editor need a real task identifier (7-char hex metadata.identifier, NOT the filename).
    $routeId = if ($route -eq 'detail' -or $route -eq 'editor') { '2a7be13' } else { '' }
    foreach ($theme in @('light','dark')) {
        $mode = if ($theme -eq 'dark') { 'yes' } else { 'no' }
        & adb -s $Serial shell cmd uimode night $mode 2>&1 | Out-Null
        & adb -s $Serial shell am force-stop $pkg 2>&1 | Out-Null
        Start-Sleep -Milliseconds 500
        if ($routeId) { & adb -s $Serial shell am start -n $entry -e platform_route $route -e platform_route_id $routeId 2>&1 | Out-Null } else { & adb -s $Serial shell am start -n $entry -e platform_route $route 2>&1 | Out-Null }
        $fg = Wait-Foreground 20
        Start-Sleep -Seconds $SettleSec
        $shot = Join-Path $outDir ("$route-$theme.png")
        & cmd /c "adb -s $Serial exec-out screencap -p > `"$shot`"" 2>$null | Out-Null
        $bytes = 0
        if (Test-Path $shot) { $bytes = (Get-Item $shot).Length }
        $fgNow = ((& adb -s $Serial shell dumpsys activity activities 2>&1) | Select-String -Pattern 'topResumedActivity' | Select-Object -First 1)
        $res = if (-not $fg) { 'NOT-FOREGROUND' } elseif ($bytes -lt 20000) { 'EMPTY' } else { 'PASS' }
        if ($res -eq 'PASS') { $pass++ } else { $fail++ }
        $rows += "$route,$theme,$($fg.ToString().ToLower()),$bytes,$res"
        Write-Host ("  {0,-12} {1,-5} fg={2} bytes={3} {4}" -f $route, $theme, $fg, $bytes, $res)
    }
}

& adb -s $Serial shell cmd uimode night no 2>&1 | Out-Null
& adb -s $Serial shell wm size reset 2>&1 | Out-Null
& adb -s $Serial shell wm density reset 2>&1 | Out-Null
Restore-Bench
Write-Host "restored: night=no, wm size/density reset, bench packages re-enabled"

$rows | Out-File -FilePath $log -Encoding utf8
Write-Host "`ntheme capture: PASS=$pass FAIL=$fail (total $($pass + $fail))"
Write-Host "evidence: $outDir"
if ($fail -gt 0) { exit 1 }
exit 0