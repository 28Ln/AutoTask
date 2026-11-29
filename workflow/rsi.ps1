# rsi.ps1 - AutoTask RSI single-round regression runner (ASCII only for PS 5.1)
# Usage: .\workflow\rsi.ps1 -Round 1 [-SkipClean] [-SkipLint] [-SkipDevice] [-Quick]
# Exits non-zero on required-step failure. Evidence -> docs\audit\evidence\round-<N>\.
# Steps: clean -> assembleDebug -> test -> lint -> (device) connectedAndroidTest -> scorecard -> Gate

[CmdletBinding()]
param(
    [int]$Round = 1,
    [switch]$SkipClean,
    [switch]$SkipLint,
    [switch]$SkipDevice,
    [switch]$Quick
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo

$jdk = 'C:\Program Files\Zulu\zulu-17'
if (-not (Test-Path $jdk)) { Write-Host "FATAL: JDK17 not found at $jdk" -ForegroundColor Red; exit 3 }
$env:JAVA_HOME = $jdk

$evidenceDir = Join-Path $repo "docs\audit\evidence\round-$Round"
New-Item -ItemType Directory -Force -Path $evidenceDir | Out-Null
$auditDir = Join-Path $repo "docs\audit"
New-Item -ItemType Directory -Force -Path $auditDir | Out-Null

$sw = [System.Diagnostics.Stopwatch]::StartNew()
$results = New-Object System.Collections.ArrayList

function Run-Step {
    param([string]$Name, [string]$LogName, [scriptblock]$Block, [bool]$Required = $true)
    Write-Host "`n===== [$Name] =====" -ForegroundColor Cyan
    $log = Join-Path $evidenceDir $LogName
    $start = Get-Date
    $code = 0
    try {
        & $Block 2>&1 | Tee-Object -FilePath $log
        $code = $LASTEXITCODE
        if ($null -eq $code) { $code = 0 }
    } catch {
        $_ | Out-String | Tee-Object -FilePath $log -Append
        $code = 1
    }
    $dur = [int]((Get-Date) - $start).TotalSeconds
    $status = if ($code -eq 0) { 'PASS' } else { 'FAIL' }
    [void]$results.Add([pscustomobject]@{ Step = $Name; Status = $status; Exit = $code; Seconds = $dur; Log = $LogName; Required = $Required })
    Write-Host ("[$Name] $status (exit=$code, ${dur}s)") -ForegroundColor $(if ($code -eq 0) { 'Green' } else { 'Red' })
}

function Invoke-Gradle {
    param([string[]]$Tasks)
    & .\gradlew.bat @Tasks --console=plain
}

# --- 1. clean ---
if (-not $SkipClean -and -not $Quick) {
    Run-Step -Name 'clean' -LogName 'clean.log' -Block { Invoke-Gradle @('clean') } -Required $false
} else {
    Write-Host "`n===== [clean] SKIPPED =====" -ForegroundColor DarkGray
}

# --- 2. assembleDebug ---
Run-Step -Name 'assembleDebug' -LogName 'assembleDebug.log' -Block { Invoke-Gradle @(':app:assembleDebug') }

# --- 3. test (JVM) ---
Run-Step -Name 'test' -LogName 'test.log' -Block { Invoke-Gradle @(':app:testDebugUnitTest', ':tasker-engine:test') }

# --- 4. lint (advisory) ---
if (-not $SkipLint) {
    Run-Step -Name 'lint' -LogName 'lint.log' -Block { Invoke-Gradle @(':app:lintDebug') } -Required $false
} else {
    Write-Host "`n===== [lint] SKIPPED =====" -ForegroundColor DarkGray
}

# --- 5. connectedAndroidTest (device) ---
$devicePresent = $false
try {
    $devs = (& adb devices) 2>&1
    $devicePresent = ($devs | Select-String -Pattern "\sdevice$" -Quiet)
} catch { $devicePresent = $false }

if ($SkipDevice) {
    Write-Host "`n===== [connectedAndroidTest] SKIPPED (-SkipDevice) =====" -ForegroundColor DarkGray
    [void]$results.Add([pscustomobject]@{ Step = 'connected'; Status = 'SKIP'; Exit = 0; Seconds = 0; Log = ''; Required = $false })
} elseif (-not $devicePresent) {
    Write-Host "`n===== [connectedAndroidTest] SKIPPED (no device; E2 coverage) =====" -ForegroundColor Yellow
    [void]$results.Add([pscustomobject]@{ Step = 'connected'; Status = 'SKIP'; Exit = 0; Seconds = 0; Log = ''; Required = $false })
} else {
    Run-Step -Name 'connected' -LogName 'connected.log' -Block { Invoke-Gradle @(':app:connectedAndroidTest') }
}

# --- 6. scorecard ---
$overall = $null
$scorecardCsv = Join-Path $auditDir 'scorecard.csv'
if (Test-Path $scorecardCsv) {
    Write-Host "`n===== [scorecard] aggregating =====" -ForegroundColor Cyan
    $rows = Import-Csv $scorecardCsv
    $dimMax = @{ 'func' = 30; 'ux' = 20; 'design' = 20; 'robust' = 15; 'maint' = 15 }
    $sumW = 0.0; $sumWS = 0.0
    foreach ($r in $rows) {
        $score = [double]$r.score
        if ($r.evidence -eq 'E0') { $score = 0 }
        if ($score -gt 5) { $score = 5 }
        if ($score -lt 0) { $score = 0 }
        $w = if ($dimMax.ContainsKey($r.dimension)) { $dimMax[$r.dimension] } else { 10 }
        $sumW += $w
        $sumWS += $w * ($score / 5.0)
    }
    if ($sumW -gt 0) {
        $overall5 = $sumWS / $sumW * 5.0
        $overall = [math]::Round($overall5, 2)
        Write-Host ("Scorecard overall: {0} / 5.00  ({1} rows)" -f $overall, $rows.Count) -ForegroundColor Green
    }
    [void]$results.Add([pscustomobject]@{ Step = 'scorecard'; Status = 'PASS'; Exit = 0; Seconds = 0; Log = 'scorecard.csv'; Required = $false })
} else {
    Write-Host "`n===== [scorecard] no docs/audit/scorecard.csv yet =====" -ForegroundColor Yellow
    [void]$results.Add([pscustomobject]@{ Step = 'scorecard'; Status = 'SKIP'; Exit = 0; Seconds = 0; Log = ''; Required = $false })
}

# --- 7. summary json ---
$sw.Stop()
$summary = [pscustomobject]@{
    round       = $Round
    timestamp   = (Get-Date).ToString('s')
    durationSec = [int]$sw.Elapsed.TotalSeconds
    overall5    = $overall
    steps       = $results
}
$summaryPath = Join-Path $evidenceDir 'summary.json'
$summary | ConvertTo-Json -Depth 5 | Out-File -FilePath $summaryPath -Encoding utf8

# --- 8. Gate ---
$requiredFail = @($results | Where-Object { $_.Required -and $_.Status -eq 'FAIL' })
$buildPass = ($results | Where-Object { $_.Step -eq 'assembleDebug' }).Status -eq 'PASS'
$testPass  = ($results | Where-Object { $_.Step -eq 'test' }).Status -eq 'PASS'
$connRow   = $results | Where-Object { $_.Step -eq 'connected' }
$connPass  = ($connRow.Status -eq 'PASS') -or ($connRow.Status -eq 'SKIP')
$scorePass = ($null -ne $overall) -and ($overall -ge 4.0)

Write-Host "`n================ GATE (round $Round) ================" -ForegroundColor Magenta
Write-Host ("build green   : {0}" -f $buildPass)
Write-Host ("tests green   : {0}" -f $testPass)
Write-Host ("connected     : {0} ({1})" -f $connPass, $connRow.Status)
Write-Host ("scorecard >=4 : {0} ({1})" -f $scorePass, $(if ($null -ne $overall) { "$overall/5" } else { 'n/a' }))
Write-Host ("evidence      : docs/audit/evidence/round-$Round/")
Write-Host "====================================================="

foreach ($r in $results) {
    $c = switch ($r.Status) { 'PASS' { 'Green' } 'FAIL' { 'Red' } default { 'Yellow' } }
    Write-Host ("  {0,-16} {1}" -f $r.Step, $r.Status) -ForegroundColor $c
}

if ($requiredFail.Count -gt 0) {
    Write-Host ("`nRSI FAILED: {0} required step(s) failed." -f $requiredFail.Count) -ForegroundColor Red
    exit 1
}
Write-Host "`nRSI PASSED (required steps)." -ForegroundColor Green
exit 0
