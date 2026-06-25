#!/bin/bash

echo "========================================"
echo "postalhub Pricing Example - Test Requests"
echo "========================================"
echo ""

BASE_URL="http://localhost:8080"
FACTURATION_URL="http://localhost:8083"

# Test 1: Happy Path - Standard dispatch
echo "Test 1: Happy Path - Standard dispatch"
echo "---------------------------------------"
curl -X POST $BASE_URL/api/dispatch/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-001",
    "documentPath": "/docs/valid.pdf",
    "modeEnvoi": "STANDARD",
    "destination": "Lyon, France"
  }'
echo ""
echo ""
sleep 2

# Test 2: Recommandé dispatch
echo "Test 2: Recommandé dispatch"
echo "----------------------------"
curl -X POST $BASE_URL/api/dispatch/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-002",
    "documentPath": "/docs/document.pdf",
    "modeEnvoi": "RECOMMANDE",
    "destination": "Paris, France"
  }'
echo ""
echo ""
sleep 2

# Test 3: LRE dispatch
echo "Test 3: LRE dispatch"
echo "--------------------"
curl -X POST $BASE_URL/api/dispatch/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-003",
    "documentPath": "/docs/contract.pdf",
    "modeEnvoi": "LRE",
    "destination": "contact@example.com"
  }'
echo ""
echo ""
sleep 2

# Test 4: Production failure (invalid document)
echo "Test 4: Production failure - Invalid document"
echo "----------------------------------------------"
curl -X POST $BASE_URL/api/dispatch/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-004",
    "documentPath": "/docs/invalid.pdf",
    "modeEnvoi": "STANDARD",
    "destination": "Marseille, France"
  }'
echo ""
echo ""
sleep 2

# Test 5: Expedition failure (unreachable destination)
echo "Test 5: Expedition failure - Unreachable destination"
echo "-----------------------------------------------------"
curl -X POST $BASE_URL/api/dispatch/start \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "CLIENT-005",
    "documentPath": "/docs/valid.pdf",
    "modeEnvoi": "LRE",
    "destination": "unreachable@example.com"
  }'
echo ""
echo ""
sleep 2

# Test 6: Create invoice manually
echo "Test 6: Create invoice manually"
echo "--------------------------------"
curl -X POST $FACTURATION_URL/api/factures \
  -H "Content-Type: application/json" \
  -d '{
    "reference": "INV-TEST-001",
    "clientId": "CLIENT-001",
    "montant": 12.50,
    "envoiId": "ENV-MANUAL"
  }'
echo ""
echo ""
sleep 1

# Test 7: Get invoice by reference
echo "Test 7: Get invoice by reference"
echo "---------------------------------"
curl -X GET $FACTURATION_URL/api/factures/INV-TEST-001
echo ""
echo ""
sleep 1

# Test 8: Get invoices by client
echo "Test 8: Get invoices by client"
echo "-------------------------------"
curl -X GET $FACTURATION_URL/api/factures/client/CLIENT-001
echo ""
echo ""

echo "========================================"
echo "All tests completed!"
echo "========================================"
echo ""
echo "Check the Kafka UI at http://localhost:8090 to see message flow"
echo "Check OrqueIO Cockpit at http://localhost:8080/camunda to see process instances"
