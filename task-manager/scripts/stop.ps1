param([switch]$Database)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$LocalDir = Join-Path $ProjectRoot '.local'
$AppPidFile = Join-Path $LocalDir 'app.pid'

if (Test-Path -LiteralPath $AppPidFile) {
    $appPid = [int](Get-Content -LiteralPath $AppPidFile -Raw).Trim()
    $process = Get-CimInstance -ClassName Win32_Process -Filter "ProcessId = $appPid"
    $expectedJar = Join-Path $ProjectRoot 'target\task-manager-0.1.0.jar'
    if ($process -and $process.Name -eq 'java.exe' -and $process.CommandLine.Contains($expectedJar)) {
        Stop-Process -Id $appPid
        Write-Host 'Spring Boot stopped.'
    } elseif ($process) {
        throw 'The application PID belongs to an unrelated process.'
    }
    Remove-Item -LiteralPath $AppPidFile
}

if ($Database) {
    $mysqlPidFile = Join-Path $LocalDir 'mysql.pid'
    $rootClientFile = Join-Path $LocalDir 'mysql-root.ini'
    if (Test-Path -LiteralPath $mysqlPidFile) {
        $mysqlPid = [int](Get-Content -LiteralPath $mysqlPidFile -Raw).Trim()
        $process = Get-CimInstance -ClassName Win32_Process -Filter "ProcessId = $mysqlPid"
        $expectedData = Join-Path $LocalDir 'mysql-data'
        if ($process -and $process.Name -eq 'mysqld.exe' -and $process.CommandLine.Contains($expectedData)) {
            $mysqlAdmin = Join-Path (Split-Path -Parent $process.ExecutablePath) 'mysqladmin.exe'
            & $mysqlAdmin "--defaults-extra-file=$rootClientFile" shutdown
            if ($LASTEXITCODE -ne 0) { throw 'MySQL shutdown failed.' }
            Write-Host 'Project MySQL stopped.'
        } elseif ($process) {
            throw 'The MySQL PID belongs to an unrelated process.'
        }
    }
}
