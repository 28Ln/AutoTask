# AutoTask core gates (PowerShell 5.1+)
# Usage: .\scripts\governance\check_all.ps1
$ErrorActionPreference = "Continue"
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
Push-Location $root
$failed = @()

function Run-Gate([string]$name, [scriptblock]$block) {
    Write-Host "=== $name ==="
    & $block
    if ($LASTEXITCODE -ne 0) { $failed += $name }
}

Run-Gate "check_core" { python scripts/governance/check_core.py --json }
Run-Gate "check_evidence" { python scripts/governance/check_evidence.py --json }
Run-Gate "check_repo" { node tools/check_repo.js }
Run-Gate "check_repo_hygiene" { node tools/check_repo_hygiene.js }
Run-Gate "check_root_whitelist" { node tools/check_root_whitelist.js }
Run-Gate "check_presets" { node tools/check_presets.js app/src/main/assets/presets.xtsks }
Run-Gate "progress_check" { node tools/progress.js --check }
Run-Gate "validate_dashboard" { node tools/validate-dashboard.js }
Run-Gate "check_freshness" { node tools/check_freshness.js }
Run-Gate "check_icon_map" { node tools/check_icon_map.js }

Pop-Location
if ($failed.Count -gt 0) {
    Write-Host "FAILED: $($failed -join ', ')"
    exit 1
}
Write-Host "ALL GATES PASS"
exit 0
