param([int]$Port = 8080)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$BaseUrl = "http://127.0.0.1:$Port"
$listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
$listener.Start()
$closedPort = $listener.LocalEndpoint.Port
$listener.Stop()

function Invoke-JsonPost([string]$Path, [hashtable]$Body) {
    Invoke-RestMethod -Method Post -Uri "$BaseUrl$Path" -ContentType 'application/json' -Body ($Body | ConvertTo-Json -Compress)
}

$cases = @(
    @{ Name = 'CSV success'; Type = 'CSV'; Location = (Join-Path $ProjectRoot 'demo-data\orders.csv'); Status = 'SUCCESS'; Code = $null; Rows = 3 },
    @{ Name = 'CSV bad columns'; Type = 'CSV'; Location = (Join-Path $ProjectRoot 'demo-data\bad-columns.csv'); Status = 'FAILED'; Code = 'BAD_FORMAT'; Rows = 0 },
    @{ Name = 'CSV file missing'; Type = 'CSV'; Location = (Join-Path $ProjectRoot 'demo-data\missing.csv'); Status = 'FAILED'; Code = 'MISSING_SOURCE'; Rows = 0 },
    @{ Name = 'HTTP JSON success'; Type = 'HTTP'; Location = "$BaseUrl/demo/orders"; Status = 'SUCCESS'; Code = $null; Rows = 3 },
    @{ Name = 'HTTP unreachable'; Type = 'HTTP'; Location = "http://127.0.0.1:$closedPort/orders"; Status = 'FAILED'; Code = 'HTTP_REQUEST_FAILED'; Rows = 0 },
    @{ Name = 'HTTP unavailable'; Type = 'HTTP'; Location = "$BaseUrl/demo/unavailable"; Status = 'FAILED'; Code = 'HTTP_REQUEST_FAILED'; Rows = 0 },
    @{ Name = 'HTTP invalid JSON'; Type = 'HTTP'; Location = "$BaseUrl/demo/bad-json"; Status = 'FAILED'; Code = 'BAD_JSON'; Rows = 0 }
)

$summary = foreach ($case in $cases) {
    Write-Host "`n--- $($case.Name) ---"
    $source = Invoke-JsonPost '/api/data-sources' @{ name = $case.Name; type = $case.Type; location = $case.Location }
    $task = Invoke-JsonPost '/api/tasks' @{ name = $case.Name; dataSourceId = $source.id }
    $run = Invoke-JsonPost "/api/tasks/$($task.id)/runs" @{}
    $saved = Invoke-RestMethod -Uri "$BaseUrl/api/runs/$($run.id)"
    $logs = Invoke-RestMethod -Uri "$BaseUrl/api/runs/$($run.id)/logs"

    if ($saved.status -ne $case.Status -or $saved.errorCode -ne $case.Code -or $saved.rowCount -ne $case.Rows) {
        throw "Unexpected run state for $($case.Name): $($saved | ConvertTo-Json -Compress)"
    }
    if ($logs.Count -ne 2 -or $logs[0].message -notlike 'START*' -or $logs[1].message -notlike "$($saved.status)*") {
        throw "The expected start and completion logs are missing for run $($saved.id)."
    }
    Write-Host "Data source $($source.id), task $($task.id), run $($saved.id)"
    foreach ($log in $logs) { Write-Host "$($log.level) $($log.message)" }

    if ($saved.status -eq 'SUCCESS') {
        $rows = @(Get-Content -LiteralPath $saved.resultPath -Encoding utf8)
        if ($rows.Count -ne $case.Rows) { throw "Unexpected result file record count." }
        foreach ($row in $rows) { Write-Host $row }
    } elseif ($null -ne $saved.resultPath) {
        throw 'A failed run unexpectedly returned a result path.'
    }

    [pscustomobject]@{
        Case = $case.Name
        SourceId = $source.id
        TaskId = $task.id
        RunId = $saved.id
        Status = $saved.status
        Rows = $saved.rowCount
        Error = $saved.errorCode
    }
}

Write-Host "`nAll $($summary.Count) scenarios passed."
$summary | Format-Table -AutoSize
