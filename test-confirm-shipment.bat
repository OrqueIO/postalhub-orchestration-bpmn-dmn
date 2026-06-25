@echo off
REM ========================================
REM  postalhub Workflow - Confirm Shipment
REM ========================================

echo.
echo ========================================
echo   Confirm Shipment
echo ========================================
echo.

set /p SHIPMENT_ID="Enter shipmentId (e.g., SHIP-12345678): "
set /p PROCESS_ID="Enter processInstanceId: "

echo.
echo Confirming shipment: %SHIPMENT_ID%
echo.

curl -X POST http://localhost:8080/api/shipments/confirm ^
  -H "Content-Type: application/json" ^
  -d "{\"shipmentId\": \"%SHIPMENT_ID%\", \"processInstanceId\": \"%PROCESS_ID%\", \"confirmedBy\": \"client@demo.com\"}"

echo.
echo.
echo ========================================
echo Confirmation sent!
echo ========================================
echo.
echo Check the logs in the service terminals to see the workflow execution.
echo.
echo To check the invoice, run:
echo curl http://localhost:8083/api/invoices/shipment/%SHIPMENT_ID%
echo.

pause
