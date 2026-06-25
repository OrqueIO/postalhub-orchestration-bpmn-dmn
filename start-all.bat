@echo off
echo ========================================
echo Starting postalhub Pricing Example
echo ========================================
echo.

echo [1/5] Starting Kafka infrastructure...
docker-compose up -d
echo Waiting for Kafka to be ready (10 seconds)...
timeout /t 10 /nobreak >nul

echo.
echo [2/5] Starting orchestrator-service (port 8080)...
start "postalhub Saga Service" cmd /k "cd orchestrator-service && mvn spring-boot:run"
timeout /t 5 /nobreak >nul

echo.
echo [3/5] Starting production-service (port 8081)...
start "Production Service" cmd /k "cd production-service && mvn spring-boot:run"
timeout /t 3 /nobreak >nul

echo.
echo [4/5] Starting expedition-service (port 8082)...
start "Expedition Service" cmd /k "cd expedition-service && mvn spring-boot:run"
timeout /t 3 /nobreak >nul

echo.
echo [5/5] Starting facturation-service (port 8083)...
start "Facturation Service" cmd /k "cd facturation-service && mvn spring-boot:run"

echo.
echo ========================================
echo All services are starting!
echo ========================================
echo.
echo Wait 30-60 seconds for all services to be ready, then access:
echo.
echo   - Saga Orchestrator API:  http://localhost:8080/api/dispatch
echo   - OrqueIO Cockpit:        http://localhost:8080/camunda
echo   - Facturation API:        http://localhost:8083/api/factures
echo   - Kafka UI:               http://localhost:8090
echo.
echo ========================================
pause
