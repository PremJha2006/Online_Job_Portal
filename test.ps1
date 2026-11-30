Write-Host "===================================================" -ForegroundColor Cyan
Write-Host "  CareerPulse Java - Automated JUnit 5 Test Suite  " -ForegroundColor Cyan
Write-Host "===================================================" -ForegroundColor Cyan

$m2 = Join-Path $env:USERPROFILE ".m2\repository"
$jars = @(
    (Join-Path $m2 "com\h2database\h2\2.2.224\h2-2.2.224.jar"),
    (Join-Path $m2 "org\junit\jupiter\junit-jupiter-api\5.10.2\junit-jupiter-api-5.10.2.jar"),
    (Join-Path $m2 "org\junit\jupiter\junit-jupiter-engine\5.10.2\junit-jupiter-engine-5.10.2.jar"),
    (Join-Path $m2 "org\junit\jupiter\junit-jupiter-params\5.10.2\junit-jupiter-params-5.10.2.jar"),
    (Join-Path $m2 "org\junit\platform\junit-platform-commons\1.10.2\junit-platform-commons-1.10.2.jar"),
    (Join-Path $m2 "org\junit\platform\junit-platform-engine\1.10.2\junit-platform-engine-1.10.2.jar"),
    (Join-Path $m2 "org\junit\platform\junit-platform-launcher\1.10.2\junit-platform-launcher-1.10.2.jar"),
    (Join-Path $m2 "org\opentest4j\opentest4j\1.3.0\opentest4j-1.3.0.jar"),
    (Join-Path $m2 "org\apiguardian\apiguardian-api\1.1.2\apiguardian-api-1.1.2.jar")
)

foreach ($j in $jars) {
    if (-not (Test-Path $j)) {
        Write-Host "[ERROR] Missing required JAR: $j" -ForegroundColor Red
        exit 1
    }
}

$cp = $jars -join ";"
New-Item -ItemType Directory -Force -Path "target\classes" | Out-Null
New-Item -ItemType Directory -Force -Path "target\test-classes" | Out-Null

Write-Host "[1/3] Compiling main Java sources..." -ForegroundColor Yellow
(Get-ChildItem -Recurse -Filter *.java src\main\java).FullName | ForEach-Object { "`"$($_ -replace '\\','/')`"" } | Set-Content -Encoding ASCII target\sources.txt
& javac -cp $cp -d target\classes "@target\sources.txt"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "[2/3] Compiling JUnit 5 test sources..." -ForegroundColor Yellow
(Get-ChildItem -Recurse -Filter *.java src\test\java).FullName | ForEach-Object { "`"$($_ -replace '\\','/')`"" } | Set-Content -Encoding ASCII target\test-sources.txt
& javac -cp "target\classes;$cp" -d target\test-classes "@target\test-sources.txt"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "[3/3] Running JUnit 5 Test Suite..." -ForegroundColor Green
& java -cp "target\test-classes;target\classes;$cp" com.jobportal.TestConsoleRunner
exit $LASTEXITCODE
