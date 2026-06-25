# 🚀 Script PowerShell pour Démarrer Tous les Services postalhub
# Usage: .\start-all-services.ps1

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  postalhub Workflow - Startup Script" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Vérifier Docker
Write-Host "[1/6] Checking Docker..." -ForegroundColor Yellow
$dockerRunning = docker info 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Host "❌ ERROR: Docker is not running. Please start Docker Desktop first." -ForegroundColor Red
    exit 1
}
Write-Host "✅ Docker is running" -ForegroundColor Green
Write-Host ""

# Démarrer Kafka avec Docker Compose
Write-Host "[2/6] Starting Kafka & Zookeeper..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "docker-compose up" -WindowStyle Normal
Write-Host "⏳ Waiting 30 seconds for Kafka to be ready..." -ForegroundColor Yellow
Start-Sleep -Seconds 30
Write-Host "✅ Kafka should be ready on localhost:9092" -ForegroundColor Green
Write-Host ""

# Démarrer Saga Service (Port 8080)
Write-Host "[3/6] Starting Saga Service (Port 8080)..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd orchestrator-service; mvn spring-boot:run" -WindowStyle Normal
Start-Sleep -Seconds 3
Write-Host "✅ Saga Service starting..." -ForegroundColor Green
Write-Host ""

# Démarrer Production Service (Port 8081)
Write-Host "[4/6] Starting Production Service (Port 8081)..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd production-service; mvn spring-boot:run" -WindowStyle Normal
Start-Sleep -Seconds 3
Write-Host "✅ Production Service starting..." -ForegroundColor Green
Write-Host ""

# Démarrer Shipping Service (Port 8082)
Write-Host "[5/6] Starting Shipping Service (Port 8082)..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd shipping-service; mvn spring-boot:run" -WindowStyle Normal
Start-Sleep -Seconds 3
Write-Host "✅ Shipping Service starting..." -ForegroundColor Green
Write-Host ""

# Démarrer Billing Service (Port 8083)
Write-Host "[6/6] Starting Billing Service (Port 8083)..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd billing-service; mvn spring-boot:run" -WindowStyle Normal
Start-Sleep -Seconds 3
Write-Host "✅ Billing Service starting..." -ForegroundColor Green
Write-Host ""

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  All Services Starting!" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "Please wait 1-2 minutes for all services to fully start." -ForegroundColor Yellow
Write-Host ""
Write-Host "Check service health with:" -ForegroundColor Cyan
Write-Host "  curl http://localhost:8080/actuator/health" -ForegroundColor White
Write-Host "  curl http://localhost:8081/actuator/health" -ForegroundColor White
Write-Host "  curl http://localhost:8082/actuator/health" -ForegroundColor White
Write-Host "  curl http://localhost:8083/actuator/health" -ForegroundColor White
Write-Host ""
Write-Host "To trigger the workflow, run:" -ForegroundColor Cyan
Write-Host "  .\test-workflow.bat" -ForegroundColor White
Write-Host ""
Write-Host "To stop all services: Close all PowerShell windows or press Ctrl+C" -ForegroundColor Yellow
Write-Host ""
