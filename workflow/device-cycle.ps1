# device-cycle.ps1 - the ONLY restart channel for device lifecycle (ASCII only)
# Usage: .\workflow\device-cycle.ps1 [-Serial emulator-5554] [-ColdBoot [-AvdName NAME]] [-Apk path] [-CaptureSeconds 20]
# Steps: gradle --stop -> adb reload -> (cold boot AVD) -> install -r -> force-stop -> launch -> capture logcat
# Exit non-zero on failure or on fatal exception/ANR detected.

[CmdletBinding()]
param(
    [string]$Serial = '',
    [switch]$ColdBoot,
    [string]$AvdName = '',
    [string]$Apk = '',
    [int]$CaptureSeconds = 20,
    [switch]$RestartAdb
)

$ErrorActionPreference = 'Continue'
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo
$env:JAVA_HOME = 'C:\Program Files\Zulu\zulu-17'

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$evDir = Join-Path $repo "docs\audit\evidence\device-cycle\$stamp"
New-Item -ItemType Directory -Force -Path $evDir | Out-Null

function Fail($msg) { Write-Host "DEVICE-CYCLE FAIL: $msg" -ForegroundColor Red; exit 1 }
function Info($msg) { Write-Host "[device-cycle] $msg" -ForegroundColor Cyan }

$pkg = 'top.xjunz.tasker'
$launch = "$pkg/.ui.EntryRouterActivity"

if (-not $Serial) {
    $devs = (& adb devices) 2>&1 | Select-String -Pattern "^(\S+)\s+device$"
    if ($devs.Count -ge 1) { $Serial = ($devs[0].Matches[0].Groups[1].Value) } else { $Serial = '' }
}
Info "serial = '$Serial'"

Info 'gradle --stop'
& .\gradlew.bat --stop | Out-Null

# Optional adb server restart. Off by default: on a TCP emulator it drops the device to
# 'offline' and takes a few seconds to re-attach. Use -RestartAdb only when needed.
if ($RestartAdb) {
    Info 'adb kill-server/start-server'
    & adb kill-server 2>&1 | Out-Null
    & adb start-server 2>&1 | Out-Null
}

if ($ColdBoot) {
    if (-not $AvdName) {
        $emuExe0 = if ($env:ANDROID_SDK_ROOT -and (Test-Path "$env:ANDROID_SDK_ROOT\emulator\emulator.exe")) { "$env:ANDROID_SDK_ROOT\emulator\emulator.exe" } else { 'emulator' }
        $avds = (& $emuExe0 -list-avds) 2>&1
        $AvdName = ($avds | Where-Object { $_ -and $_ -notmatch 'ERROR' } | Select-Object -First 1)
    }
    if (-not $AvdName) { Fail 'no AVD name found for cold boot' }
    if ($Serial) { & adb -s $Serial emu kill 2>&1 | Out-Null; Start-Sleep -Seconds 3 }
    $emuExe = if ($env:ANDROID_SDK_ROOT -and (Test-Path "$env:ANDROID_SDK_ROOT\emulator\emulator.exe")) { "$env:ANDROID_SDK_ROOT\emulator\emulator.exe" } else { 'emulator' }
    Info "cold boot AVD '$AvdName' (-no-snapshot-load)"
    Start-Process -FilePath $emuExe -ArgumentList @('-avd', $AvdName, '-no-snapshot-load', '-no-boot-anim') -WindowStyle Minimized
    & adb wait-for-device 2>&1 | Out-Null
    $booted = $false
    for ($i = 0; $i -lt 120; $i++) {
        $b = (& adb shell getprop sys.boot_completed 2>&1) -join ''
        if ($b.Trim() -eq '1') { $booted = $true; break }
        Start-Sleep -Seconds 2
    }
    if (-not $booted) { Fail 'boot_completed not reached in 240s' }
    Info 'boot completed'
    if (-not $Serial) { $Serial = 'emulator-5554' }
}

if (-not $Serial) { Fail 'no device serial' }

# adb server restart can transiently drop a TCP emulator to 'offline'; poll until it re-attaches.
# NOTE: do NOT call 'adb reconnect' here - on this emulator it cycles device->authorizing->offline.
Info "waiting for $Serial to be online ..."
$online = $false
for ($i = 0; $i -lt 45; $i++) {
    $row = (& adb devices 2>&1) | Select-String -Pattern "^$([regex]::Escape($Serial))\s+device$"
    if ($row) { $online = $true; break }
    Start-Sleep -Seconds 2
}
if (-not $online) { Fail "device $Serial not online after wait" }
Info 'device online'

if (-not $Apk) {
    $cand = Join-Path $repo 'app\build\outputs\apk\debug\app-debug.apk'
    if (Test-Path $cand) { $Apk = $cand } else { Fail "APK not found at $cand (run assembleDebug first)" }
}
Info "apk = $Apk"

Info 'adb install -r'
& adb -s $Serial install -r $Apk 2>&1 | Tee-Object -FilePath (Join-Path $evDir 'install.log')
if ($LASTEXITCODE -and $LASTEXITCODE -ne 0) { Fail 'install failed' }

Info 'force-stop'
& adb -s $Serial shell am force-stop $pkg 2>&1 | Out-Null

& adb -s $Serial logcat -c 2>&1 | Out-Null
Info "launch $launch"
& adb -s $Serial shell am start -W -n $launch 2>&1 | Tee-Object -FilePath (Join-Path $evDir 'launch.log')
if ($LASTEXITCODE -and $LASTEXITCODE -ne 0) { Fail 'launch failed' }

Info "capture logcat for ${CaptureSeconds}s"
Start-Sleep -Seconds $CaptureSeconds
$logPath = Join-Path $evDir 'logcat.txt'
& adb -s $Serial logcat -d -v threadtime 2>&1 | Out-File -FilePath $logPath -Encoding utf8

$crashes = Select-String -Path $logPath -Pattern 'FATAL EXCEPTION|ANR in|Force finishing'
if ($crashes) {
    Write-Host "`nCRASHES/ANRs detected:" -ForegroundColor Red
    $crashes | ForEach-Object { Write-Host ("  " + $_.Line) -ForegroundColor Red }
    Write-Host "evidence: $evDir" -ForegroundColor Yellow
    exit 2
}

Write-Host "`nDEVICE-CYCLE OK (no fatal exception/ANR in ${CaptureSeconds}s)." -ForegroundColor Green
Write-Host "evidence: $evDir"
exit 0
