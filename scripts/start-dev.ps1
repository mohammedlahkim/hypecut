# Starts everything HYPECUT needs on this computer, each part in its own window:
#   1. PostgreSQL + Redis (Docker)   2. backend (:8080)   3. website (:4200)   4. ngrok tunnel (only for Kick)
# Usage, from the HYPECUT folder:   .\scripts\start-dev.ps1
# Stop: close the windows (Ctrl+C in each). The databases keep running in Docker: docker compose stop

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if (-not (Test-Path "$root\.env")) {
    Write-Host "No .env file: copy .env.example to .env and fill it in first." -ForegroundColor Red
    exit 1
}

# 1. Docker must be running
docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Docker is not running: start Docker Desktop, wait until it is ready, then run this script again." -ForegroundColor Red
    exit 1
}
Write-Host "Starting PostgreSQL and Redis..." -ForegroundColor Cyan
docker compose up -d --wait

# 2. Backend
Write-Host "Starting the backend (http://localhost:8080)..." -ForegroundColor Cyan
Start-Process powershell -ArgumentList '-NoExit', '-Command', "Set-Location '$root\backend'; `$Host.UI.RawUI.WindowTitle = 'HYPECUT backend'; .\mvnw.cmd spring-boot:run"

# 3. Website
if (-not (Test-Path "$root\frontend\node_modules")) {
    Write-Host "First run: installing the website's packages (npm install)..." -ForegroundColor Cyan
    Push-Location "$root\frontend"; npm install; Pop-Location
}
Write-Host "Starting the website (http://localhost:4200)..." -ForegroundColor Cyan
Start-Process powershell -ArgumentList '-NoExit', '-Command', "Set-Location '$root\frontend'; `$Host.UI.RawUI.WindowTitle = 'HYPECUT website'; npm start"

# 4. ngrok, only if Kick is configured (Kick must be able to reach the backend from the internet)
$kickConfigured = Select-String -Path "$root\.env" -Pattern '^\s*KICK_CLIENT_ID\s*=\s*\S+' -Quiet
if ($kickConfigured) {
    if (Get-Command ngrok -ErrorAction SilentlyContinue) {
        Write-Host "Starting the ngrok tunnel for Kick..." -ForegroundColor Cyan
        Start-Process powershell -ArgumentList '-NoExit', '-Command', "`$Host.UI.RawUI.WindowTitle = 'HYPECUT ngrok'; ngrok http 8080"
    } else {
        Write-Host "Kick is configured but ngrok is not installed: Kick chat will not arrive (winget install Ngrok.Ngrok)." -ForegroundColor Yellow
    }
}

# Open the site once it answers
Write-Host "Waiting for the website..." -ForegroundColor Cyan
for ($i = 0; $i -lt 90; $i++) {
    try {
        Invoke-WebRequest -Uri 'http://localhost:4200' -UseBasicParsing -TimeoutSec 2 *> $null
        Start-Process 'http://localhost:4200'
        Write-Host "HYPECUT is running: http://localhost:4200" -ForegroundColor Green
        exit 0
    } catch {
        Start-Sleep -Seconds 2
    }
}
Write-Host "The website did not answer yet: look at the 'HYPECUT website' window." -ForegroundColor Yellow
