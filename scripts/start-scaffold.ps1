$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
if (-not (Get-Command 'mvn' -ErrorAction SilentlyContinue)) {
    throw 'Maven not found. Install JDK 17 and Maven 3.9, then open a new terminal.'
}
Push-Location $projectRoot
try {
    & mvn '-Dspring-boot.run.profiles=scaffold' spring-boot:run
    if ($LASTEXITCODE -ne 0) { throw 'Application did not start. Check the Maven output.' }
} finally {
    Pop-Location
}
