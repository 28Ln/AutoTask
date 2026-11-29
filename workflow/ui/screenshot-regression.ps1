param(
    [string]$BaselineDir = (Join-Path $PSScriptRoot '..\previews'),
    [string]$ActualDir = (Join-Path $PSScriptRoot '..\previews-actual'),
    [double]$Tolerance = 0.02
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

function Compare-Images([string]$baselinePath, [string]$actualPath, [double]$tolerance) {
    $b = [System.Drawing.Bitmap]::FromFile($baselinePath)
    $a = [System.Drawing.Bitmap]::FromFile($actualPath)
    try {
        if ($b.Width -ne $a.Width -or $b.Height -ne $a.Height) {
            return [pscustomobject]@{ Ok = $false; Diff = 1.0; Reason = "size $($b.Width)x$($b.Height) != $($a.Width)x$($a.Height)" }
        }
        $rect = New-Object System.Drawing.Rectangle(0, 0, $b.Width, $b.Height)
        $fmt = [System.Drawing.Imaging.PixelFormat]::Format32bppArgb
        $bd = $b.LockBits($rect, [System.Drawing.Imaging.ImageLockMode]::ReadOnly, $fmt)
        $ad = $a.LockBits($rect, [System.Drawing.Imaging.ImageLockMode]::ReadOnly, $fmt)
        try {
            $bytesPerPixel = 4
            $total = $b.Width * $b.Height
            $diff = 0
            $step = 2
            for ($y = 0; $y -lt $b.Height; $y += $step) {
                $rowB = $bd.Scan0 + ($y * $bd.Stride)
                $rowA = $ad.Scan0 + ($y * $ad.Stride)
                for ($x = 0; $x -lt $b.Width; $x += $step) {
                    $off = $x * $bytesPerPixel
                    $bb = [System.Runtime.InteropServices.Marshal]::ReadInt32($rowB + $off)
                    $aa = [System.Runtime.InteropServices.Marshal]::ReadInt32($rowA + $off)
                    if ($bb -ne $aa) { $diff++ }
                }
            }
            $sampled = [math]::Ceiling($b.Width / $step) * [math]::Ceiling($b.Height / $step)
            $ratio = if ($sampled -gt 0) { $diff / $sampled } else { 1.0 }
            return [pscustomobject]@{ Ok = ($ratio -le $tolerance); Diff = $ratio; Reason = '' }
        } finally {
            $b.UnlockBits($bd)
            $a.UnlockBits($ad)
        }
    } finally {
        $b.Dispose()
        $a.Dispose()
    }
}

if (-not (Test-Path $BaselineDir)) { throw "BaselineDir not found: $BaselineDir" }
if (-not (Test-Path $ActualDir)) { throw "ActualDir not found: $ActualDir" }

$failed = 0
Get-ChildItem $BaselineDir -Filter '*.png' | ForEach-Object {
    $actual = Join-Path $ActualDir $_.Name
    if (-not (Test-Path $actual)) {
        Write-Output ("MISSING  {0}" -f $_.Name)
        $script:failed++
        return
    }
    $r = Compare-Images $_.FullName $actual $Tolerance
    $pct = [math]::Round($r.Diff * 100, 2)
    if ($r.Ok) {
        Write-Output ("PASS     {0}  diff={1}%" -f $_.Name, $pct)
    } else {
        Write-Output ("FAIL     {0}  diff={1}%  {2}" -f $_.Name, $pct, $r.Reason)
        $script:failed++
    }
}

if ($failed -gt 0) {
    Write-Output "RESULT: FAIL ($failed)"
    exit 1
}
Write-Output "RESULT: PASS"
