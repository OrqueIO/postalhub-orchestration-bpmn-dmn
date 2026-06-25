#!/bin/bash

echo "========================================"
echo "Starting postalhub Pricing Example"
echo "========================================"
echo ""

echo "[1/5] Starting Kafka infrastructure..."
docker-compose up -d
echo "Waiting for Kafka to be ready (10 seconds)..."
sleep 10

echo ""
echo "[2/5] Starting orchestrator-service (port 8080)..."
cd orchestrator-service
gnome-terminal --title="postalhub Saga Service" -- bash -c "mvn spring-boot:run; exec bash" 2>/dev/null || \
  xterm -title "postalhub Saga Service" -e "mvn spring-boot:run; bash" 2>/dev/null || \
  osascript -e 'tell app "Terminal" to do script "cd '$(pwd)' && mvn spring-boot:run"' 2>/dev/null &
cd ..
sleep 5

echo ""
echo "[3/5] Starting production-service (port 8081)..."
cd production-service
gnome-terminal --title="Production Service" -- bash -c "mvn spring-boot:run; exec bash" 2>/dev/null || \
  xterm -title "Production Service" -e "mvn spring-boot:run; bash" 2>/dev/null || \
  osascript -e 'tell app "Terminal" to do script "cd '$(pwd)' && mvn spring-boot:run"' 2>/dev/null &
cd ..
sleep 3

echo ""
echo "[4/5] Starting expedition-service (port 8082)..."
cd expedition-service
gnome-terminal --title="Expedition Service" -- bash -c "mvn spring-boot:run; exec bash" 2>/dev/null || \
  xterm -title "Expedition Service" -e "mvn spring-boot:run; bash" 2>/dev/null || \
  osascript -e 'tell app "Terminal" to do script "cd '$(pwd)' && mvn spring-boot:run"' 2>/dev/null &
cd ..
sleep 3

echo ""
echo "[5/5] Starting facturation-service (port 8083)..."
cd facturation-service
gnome-terminal --title="Facturation Service" -- bash -c "mvn spring-boot:run; exec bash" 2>/dev/null || \
  xterm -title "Facturation Service" -e "mvn spring-boot:run; bash" 2>/dev/null || \
  osascript -e 'tell app "Terminal" to do script "cd '$(pwd)' && mvn spring-boot:run"' 2>/dev/null &
cd ..

echo ""
echo "========================================"
echo "All services are starting!"
echo "========================================"
echo ""
echo "Wait 30-60 seconds for all services to be ready, then access:"
echo ""
echo "  - Saga Orchestrator API:  http://localhost:8080/api/dispatch"
echo "  - OrqueIO Cockpit:        http://localhost:8080/camunda"
echo "  - Facturation API:        http://localhost:8083/api/factures"
echo "  - Kafka UI:               http://localhost:8090"
echo ""
echo "========================================"
