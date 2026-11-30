Write-Host "===================================================" -ForegroundColor Cyan
Write-Host "  Compiling and Starting CareerPulse (Java GUI)    " -ForegroundColor Cyan
Write-Host "===================================================" -ForegroundColor Cyan

$h2Jar = Join-Path $env:USERPROFILE ".m2\repository\com\h2database\h2\2.2.224\h2-2.2.224.jar"
$mysqlJar = Join-Path $env:USERPROFILE ".m2\repository\com\mysql\mysql-connector-j\8.4.0\mysql-connector-j-8.4.0.jar"

$cpItems = @("target\classes")
if (Test-Path $h2Jar) { $cpItems += $h2Jar }
if (Test-Path $mysqlJar) { $cpItems += $mysqlJar }
$cp = $cpItems -join ";"

if (-not (Test-Path "target\classes")) {
    New-Item -ItemType Directory -Force -Path "target\classes" | Out-Null
}

Write-Host "[1/2] Compiling Java source files..." -ForegroundColor Yellow
(Get-ChildItem -Recurse -Filter *.java src\main\java).FullName | ForEach-Object { "`"$($_ -replace '\\','/')`"" } | Set-Content -Encoding ASCII target\sources.txt
& javac -cp $cp -d target\classes "@target\sources.txt"

if ($LASTEXITCODE -ne 0) {
    Write-Host "[ERROR] Compilation failed!" -ForegroundColor Red
    exit $LASTEXITCODE
}

Write-Host "[2/2] Launching CareerPulse Java Swing GUI & Web Server..." -ForegroundColor Green
& java -cp $cp com.jobportal.Main $args
