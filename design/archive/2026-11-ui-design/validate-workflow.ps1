param(
    [string]$TasksFile = (Join-Path $PSScriptRoot '..\workflow-tasks.json')
)

$ErrorActionPreference = 'Stop'
$raw = Get-Content -LiteralPath $TasksFile -Raw -Encoding UTF8
$data = $raw | ConvertFrom-Json
$tasks = @($data.tasks)
$ids = @{}
$duplicates = @()

foreach ($t in $tasks) {
    if ($ids.ContainsKey($t.id)) { $duplicates += $t.id } else { $ids[$t.id] = $t }
}

$missing = @()
foreach ($t in $tasks) {
    foreach ($dep in @($t.depends_on)) {
        if (-not $ids.ContainsKey($dep)) { $missing += "$($t.id) -> $dep" }
    }
}

# Kahn topological check
$indegree = @{}
$children = @{}
foreach ($t in $tasks) {
    $indegree[$t.id] = @($t.depends_on).Count
    foreach ($dep in @($t.depends_on)) {
        if (-not $children.ContainsKey($dep)) { $children[$dep] = @() }
        $children[$dep] += $t.id
    }
}
$queue = [System.Collections.Generic.Queue[string]]::new()
foreach ($t in $tasks) { if ($indegree[$t.id] -eq 0) { $queue.Enqueue($t.id) } }
$visited = 0
while ($queue.Count -gt 0) {
    $id = $queue.Dequeue()
    $visited++
    if ($children.ContainsKey($id)) {
        foreach ($child in @($children[$id])) {
            $indegree[$child]--
            if ($indegree[$child] -eq 0) { $queue.Enqueue($child) }
        }
    }
}
$cycle = ($visited -ne $tasks.Count)

Write-Output "TASKS: $($tasks.Count)"
Write-Output "DUPLICATES: $($duplicates.Count)"
Write-Output "MISSING_DEPENDENCIES: $($missing.Count)"
Write-Output "CYCLES: $cycle"
if ($duplicates.Count) { Write-Output ("DUP: " + ($duplicates -join ', ')) }
if ($missing.Count) { Write-Output ("MISS: " + ($missing -join '; ')) }

$ready = @()
foreach ($t in $tasks) {
    if ($t.status -ne 'todo') { continue }
    $ok = $true
    foreach ($dep in @($t.depends_on)) {
        if ($ids[$dep].status -ne 'done') { $ok = $false; break }
    }
    if ($ok) { $ready += $t }
}

Write-Output "READY:"
if ($ready.Count -eq 0) {
    Write-Output "  (none: complete a task or check blocked)"
} else {
    foreach ($t in $ready) {
        Write-Output ("  {0}  {1}  [{2}]" -f $t.id, $t.title, $t.phase)
    }
}

if ($duplicates.Count -or $missing.Count -or $cycle) { exit 1 }
