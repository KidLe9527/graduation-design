param(
    [switch]$SkipBuild,
    [switch]$Background,
    [int]$Port = 8080,
    [int]$DatabasePort = 3307
)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $ProjectRoot
$LocalDir = Join-Path $ProjectRoot '.local'
New-Item -ItemType Directory -Force -Path $LocalDir | Out-Null
$env:JAVA_HOME = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'User')
if (-not $env:JAVA_HOME) { throw 'JAVA_HOME is not configured.' }
$Java = Join-Path $env:JAVA_HOME 'bin\java.exe'
$ToolRoot = Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'Programs\graduation-design-tools'
$Maven = [Environment]::GetEnvironmentVariable('MAVEN_HOME', 'User')
if (-not $Maven -or -not (Test-Path -LiteralPath (Join-Path $Maven 'bin\mvn.cmd'))) {
    $Maven = Get-ChildItem -LiteralPath $ToolRoot -Directory -Filter 'apache-maven-*' |
        Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $SkipBuild) {
    if (-not $Maven) { throw 'Maven installation was not found.' }
    & (Join-Path $Maven 'bin\mvn.cmd') -B -ntp package
    if ($LASTEXITCODE -ne 0) { throw 'Maven build failed.' }
}

$Jar = Join-Path $ProjectRoot 'target\task-manager-0.1.0.jar'
if (-not (Test-Path -LiteralPath $Jar)) { throw 'Build the project first.' }
& (Join-Path $PSScriptRoot 'start-db.ps1') -Port $DatabasePort
$env:COLLECTOR_PORT = [string]$Port
$env:COLLECTOR_RESULTS = Join-Path $ProjectRoot 'results'

if ($Background) {
    $appPidFile = Join-Path $LocalDir 'app.pid'
    if (Test-Path -LiteralPath $appPidFile) {
        $oldPid = [int](Get-Content -LiteralPath $appPidFile -Raw).Trim()
        if (Get-Process -Id $oldPid -ErrorAction SilentlyContinue) { throw 'The application is already running.' }
    }
    $process = Start-Process -FilePath $Java -ArgumentList @('-jar', "`"$Jar`"", '--spring.profiles.active=demo') `
        -WorkingDirectory $ProjectRoot -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $LocalDir 'app-out.log') `
        -RedirectStandardError (Join-Path $LocalDir 'app-err.log')
    $process.Id | Set-Content -LiteralPath $appPidFile
    for ($attempt = 0; $attempt -lt 60; $attempt++) {
        if ($process.HasExited) { throw "Spring Boot stopped. See $LocalDir\app-out.log and app-err.log." }
        try {
            $null = Invoke-RestMethod -Uri "http://127.0.0.1:$Port/api/tasks" -TimeoutSec 2
            Write-Host "Spring Boot is ready on http://127.0.0.1:$Port."
            return
        } catch { Start-Sleep -Seconds 1 }
    }
    throw 'Spring Boot did not become ready within 60 seconds.'
}

& $Java -jar $Jar --spring.profiles.active=demo
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
