@echo off
REM ========================================
REM  postalhub Workflow - Test Script
REM ========================================

echo.
echo ========================================
echo   postalhub Workflow - Test Execution
echo ========================================
echo.

REM Step 1: Start Shipment
echo [STEP 1] Starting a new shipment...
echo.

curl -X POST http://localhost:8080/api/shipments/start ^
  -H "Content-Type: application/json" ^
  -d "{\"clientId\": \"CLIENT-001\", \"documentPath\": \"/docs/lettre.pdf\", \"pageCount\": 15, \"duplexPrinting\": true, \"paperWeight\": \"80g\", \"color\": \"NB\", \"paperFormat\": \"A4\", \"shippingMode\": \"LRE\", \"destination\": \"France\", \"clientMonthlyVolume\": 600, \"archiveRequired\": false}" ^
  > response.json

echo.
echo.

REM Display response
type response.json
echo.
echo.

echo ========================================
echo Response saved to: response.json
echo ========================================
echo.
echo IMPORTANT: Copy the 'shipmentId' and 'processInstanceId' from above!
echo.
echo.

REM Step 2: Instructions for confirmation
echo [STEP 2] To confirm the shipment, run:
echo.
echo curl -X POST http://localhost:8080/api/shipments/confirm \
echo   -H "Content-Type: application/json" \
echo   -d "{\"shipmentId\": \"SHIP-XXXXXXXX\", \"processInstanceId\": \"your-process-id\", \"confirmedBy\": \"client@demo.com\"}"
echo.
echo.

REM Step 3: Instructions for checking invoice
echo [STEP 3] After confirmation completes, check the invoice:
echo.
echo curl http://localhost:8083/api/invoices/shipment/SHIP-XXXXXXXX
echo.
echo.

echo ========================================
echo Test script completed!
echo ========================================
echo.
echo Check the logs in the service terminals to see the workflow execution.
echo.

pause
