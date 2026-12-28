param([int]$Port = 3307)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$LocalDir = Join-Path $ProjectRoot '.local'
New-Item -ItemType Directory -Force -Path $LocalDir | Out-Null
$ToolRoot = Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'Programs\graduation-design-tools'
$MysqlHome = Get-ChildItem -LiteralPath $ToolRoot -Directory -Filter 'mysql-8.4*-winx64' |
    Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'bin\mysqld.exe') } |
    Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $MysqlHome) { throw 'MySQL 8.4 portable installation was not found.' }

$Mysqld = Join-Path $MysqlHome 'bin\mysqld.exe'
$Mysql = Join-Path $MysqlHome 'bin\mysql.exe'
$DataDir = Join-Path $LocalDir 'mysql-data'
$PidFile = Join-Path $LocalDir 'mysql.pid'
$SettingsFile = Join-Path $LocalDir 'database.json'
$ClientFile = Join-Path $LocalDir 'mysql-client.ini'
$RootClientFile = Join-Path $LocalDir 'mysql-root.ini'

function Test-LocalPort([int]$Number) {
    $socket = [Net.Sockets.TcpClient]::new()
    try { $socket.Connect('127.0.0.1', $Number); return $true }
    catch { return $false }
    finally { $socket.Dispose() }
}

if (Test-Path -LiteralPath $SettingsFile) {
    $settings = Get-Content -LiteralPath $SettingsFile -Raw | ConvertFrom-Json
    if ($settings.port -ne $Port) { throw 'This project database was initialized on a different port.' }
} else {
    if (Test-Path -LiteralPath $DataDir) { throw 'Existing database data has no local credential file.' }
    $settings = [pscustomobject]@{
        port = $Port
        rootPassword = [Guid]::NewGuid().ToString('N')
        appPassword = [Guid]::NewGuid().ToString('N')
        bootstrapped = $false
    }
    $settings | ConvertTo-Json | Set-Content -LiteralPath $SettingsFile -Encoding utf8
}

@"
[client]
host=127.0.0.1
port=$Port
user=collector
password=$($settings.appPassword)
"@ | Set-Content -LiteralPath $ClientFile -Encoding ascii
@"
[client]
host=127.0.0.1
port=$Port
user=root
password=$($settings.rootPassword)
"@ | Set-Content -LiteralPath $RootClientFile -Encoding ascii

if (-not (Test-Path -LiteralPath (Join-Path $DataDir 'mysql'))) {
    Write-Host 'Initializing the project-local MySQL data directory...'
    & $Mysqld --no-defaults --initialize-insecure "--basedir=$MysqlHome" "--datadir=$DataDir" --console
    if ($LASTEXITCODE -ne 0) { throw 'MySQL initialization failed. See the diagnostic output.' }
}

$running = $false
if (Test-Path -LiteralPath $PidFile) {
    $serverPid = [int](Get-Content -LiteralPath $PidFile -Raw).Trim()
    $process = Get-Process -Id $serverPid -ErrorAction SilentlyContinue
    $running = $null -ne $process -and $process.ProcessName -eq 'mysqld' -and $process.Path -eq $Mysqld
}
if (-not $running) {
    if (Test-LocalPort $Port) { throw "Port $Port is occupied by another process." }
    $arguments = @(
        '--no-defaults', "--basedir=`"$MysqlHome`"", "--datadir=`"$DataDir`"",
        "--port=$Port", '--bind-address=127.0.0.1', '--mysqlx=OFF',
        "--pid-file=`"$PidFile`"", "--log-error=`"$(Join-Path $LocalDir 'mysql-error.log')`""
    )
    $process = Start-Process -FilePath $Mysqld -ArgumentList $arguments -WindowStyle Hidden -PassThru
    for ($attempt = 0; $attempt -lt 60 -and -not (Test-LocalPort $Port); $attempt++) {
        if ($process.HasExited) { throw "MySQL stopped. See $(Join-Path $LocalDir 'mysql-error.log')." }
        Start-Sleep -Seconds 1
    }
    if (-not (Test-LocalPort $Port)) { throw 'MySQL did not become ready within 60 seconds.' }
}

# MySQL may have opened its socket before it is ready to authenticate clients.
if (-not $settings.bootstrapped) {
    $bootstrap = @"
CREATE DATABASE IF NOT EXISTS collection_manager CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'collector'@'127.0.0.1' IDENTIFIED BY '$($settings.appPassword)';
ALTER USER 'collector'@'127.0.0.1' IDENTIFIED BY '$($settings.appPassword)';
GRANT ALL PRIVILEGES ON collection_manager.* TO 'collector'@'127.0.0.1';
ALTER USER 'root'@'localhost' IDENTIFIED BY '$($settings.rootPassword)';
"@
    $null = & $Mysql "--defaults-extra-file=$RootClientFile" --batch --execute='SELECT 1' 2>$null
    if ($LASTEXITCODE -eq 0) {
        $bootstrap | & $Mysql "--defaults-extra-file=$RootClientFile" --batch
    } else {
        $bootstrap | & $Mysql --no-defaults --host=127.0.0.1 "--port=$Port" --user=root --batch
    }
    if ($LASTEXITCODE -ne 0) { throw 'Database and user initialization failed.' }
    $settings.bootstrapped = $true
    $settings | ConvertTo-Json | Set-Content -LiteralPath $SettingsFile -Encoding utf8
}

$null = & $Mysql "--defaults-extra-file=$ClientFile" --batch --database=collection_manager --execute='SELECT 1'
if ($LASTEXITCODE -ne 0) { throw 'The project account could not connect to MySQL.' }

$env:COLLECTOR_DB_URL = "jdbc:mysql://127.0.0.1:$Port/collection_manager?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8"
$env:COLLECTOR_DB_USER = 'collector'
$env:COLLECTOR_DB_PASSWORD = $settings.appPassword
Write-Host "MySQL is ready on 127.0.0.1:$Port (collection_manager)."
