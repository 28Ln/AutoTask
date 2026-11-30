# package-ui-kit.ps1 - deterministic packaging of AutoTask design assets
# Usage: .\tools\design\package-ui-kit.ps1
# Output: design\final\autotask-ui-kit.zip + design\final\MANIFEST.json

[CmdletBinding()]
param(
    [string]$RepoRoot = ''
)

$ErrorActionPreference = 'Stop'
if (-not $RepoRoot) { $RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path }
$design = Join-Path $RepoRoot 'design\final'
$zipPath = Join-Path $design 'autotask-ui-kit.zip'
$manifestPath = Join-Path $design 'MANIFEST.json'
$stage = Join-Path $RepoRoot 'build\ui-kit-stage'
$tmpZip = Join-Path $RepoRoot 'build\ui-kit.zip.tmp'

if (-not (Test-Path $design)) { throw "missing design dir: $design" }
if (Test-Path $stage) { Remove-Item -LiteralPath $stage -Recurse -Force }
New-Item -ItemType Directory -Force -Path $stage | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $stage 'evidence\ui-states') | Out-Null

$files = @(
    'autotask-ui-final-v2.html',
    'autotask-ui-final.html',
    'tokens.json',
    'UI_SPEC.md',
    'UI_STATE_MATRIX.md',
    'IMPLEMENTATION_PLAN.md',
    'README.md',
    'PROTOTYPE_INDEX.md',
    'ICON_MAP.md'
)
foreach ($f in $files) {
    $src = Join-Path $design $f
    if (-not (Test-Path $src)) { throw "missing design file: $src" }
    Copy-Item -LiteralPath $src -Destination (Join-Path $stage $f) -Force
}

foreach ($dir in @('android', 'icons', 'previews')) {
    $src = Join-Path $design $dir
    if (-not (Test-Path $src)) { throw "missing design dir: $src" }
    Copy-Item -LiteralPath $src -Destination (Join-Path $stage $dir) -Recurse -Force
}

$stateSrc = Join-Path $RepoRoot 'docs\audit\evidence\ui-states'
if (Test-Path $stateSrc) {
    Get-ChildItem -LiteralPath $stateSrc -File -Filter '*.png' | ForEach-Object {
        Copy-Item -LiteralPath $_.FullName -Destination (Join-Path $stage ('evidence\ui-states\' + $_.Name)) -Force
    }
} else {
    Write-Host "WARN: no state screenshots at $stateSrc" -ForegroundColor Yellow
}

if (Test-Path $tmpZip) { Remove-Item -LiteralPath $tmpZip -Force }
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$archive = [System.IO.Compression.ZipFile]::Open($tmpZip, [System.IO.Compression.ZipArchiveMode]::Create)
$fixedTime = [DateTimeOffset]::new(2026, 12, 1, 0, 0, 0, [TimeSpan]::Zero)
try {
    $all = Get-ChildItem -LiteralPath $stage -Recurse -File | Sort-Object FullName
    foreach ($f in $all) {
        $rel = $f.FullName.Substring($stage.Length + 1).Replace('\', '/')
        $entry = $archive.CreateEntry($rel, [System.IO.Compression.CompressionLevel]::Optimal)
        $entry.LastWriteTime = $fixedTime
        $in = [System.IO.File]::OpenRead($f.FullName)
        $out = $entry.Open()
        try { $in.CopyTo($out) } finally { $out.Dispose(); $in.Dispose() }
    }
} finally {
    $archive.Dispose()
}

Move-Item -LiteralPath $tmpZip -Destination $zipPath -Force

$zipInfo = Get-Item -LiteralPath $zipPath
$zipHash = (Get-FileHash -LiteralPath $zipPath -Algorithm SHA256).Hash.ToLowerInvariant()
$entries = @()
$z = [System.IO.Compression.ZipFile]::OpenRead($zipPath)
try {
    foreach ($e in $z.Entries) {
        if ($e.Length -eq 0 -and $e.FullName.EndsWith('/')) { continue }
        $entries += [ordered]@{
            path = $e.FullName
            bytes = $e.Length
            sha256 = ''
        }
    }
} finally { $z.Dispose() }

# Hash source files (not the zip) so the manifest can be re-verified after extraction.
foreach ($e in $entries) {
    $source = Join-Path $stage ($e.path.Replace('/', '\'))
    if (Test-Path $source) {
        $e.sha256 = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash.ToLowerInvariant()
    }
}

$manifest = [ordered]@{
    package = 'autotask-ui-kit'
    version = '2.2.0'
    generated = '2026-12-01'
    source = 'design/final'
    zip = 'design/final/autotask-ui-kit.zip'
    zipBytes = $zipInfo.Length
    zipSha256 = $zipHash
    entryCount = $entries.Count
    entries = $entries
}
$json = $manifest | ConvertTo-Json -Depth 8
[System.IO.File]::WriteAllText($manifestPath, $json.Replace("`r`n", "`n"), [System.Text.UTF8Encoding]::new($false))

Remove-Item -LiteralPath $stage -Recurse -Force
Write-Host ("ZIP: {0} ({1:N0} bytes)" -f $zipPath, $zipInfo.Length)
Write-Host ("SHA256: {0}" -f $zipHash)
Write-Host ("ENTRIES: {0}" -f $entries.Count)
Write-Host ("MANIFEST: {0}" -f $manifestPath)
