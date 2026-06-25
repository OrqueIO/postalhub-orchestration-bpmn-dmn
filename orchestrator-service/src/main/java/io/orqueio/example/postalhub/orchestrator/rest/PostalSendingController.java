package io.orqueio.example.postalhub.orchestrator.rest;

import io.orqueio.bpm.engine.RuntimeService;
import io.orqueio.bpm.engine.HistoryService;
import io.orqueio.bpm.engine.ManagementService;
import io.orqueio.bpm.engine.runtime.ProcessInstance;
import io.orqueio.bpm.engine.history.HistoricProcessInstance;
import io.orqueio.example.postalhub.orchestrator.pricing.service.ClientProfileService;
import io.orqueio.bpm.engine.runtime.IncidentQuery;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * REST API Entry Point for Postal Mail Sending Orchestration.
 *
 * This controller is the ONLY external REST interface for the entire system.
 * It orchestrates the complete postal sending workflow via BPMN/Kafka:
 * - Validation → Pricing → Confirmation → Production → Shipping → Billing
 *
 * Architecture Pattern: Saga Orchestration (Event-Driven Microservices)
 * - Commands: Sent to workers via Kafka (production, shipping, billing)
 * - Queries: Exposed here as the single API gateway
 *
 * Business Domain: Postal mail sending (courrier postal)
 * - Handles the full lifecycle of postal mail from submission to delivery
 * - Integrates pricing, printing, shipping, and billing services
 */
@Slf4j
@RestController
@RequestMapping("/api/postal-sendings")
@RequiredArgsConstructor
public class PostalSendingController {

    private final RuntimeService runtimeService;
    private final HistoryService historyService;
    private final ManagementService managementService;
    private final ClientProfileService clientProfileService;

    /**
     * Initiates a new courier shipment with pricing calculation.
     *
     * @param request Shipment details including document, pricing parameters, and destination
     * @return Response containing shipmentId and processInstanceId for tracking
     */
    @PostMapping("/start")
    public ResponseEntity<Map<String, Object>> startShipment(@RequestBody ShipmentRequest request) {
        String shipmentId = "SHIP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        Map<String, Object> variables = new HashMap<>();
        variables.put("shipmentId", shipmentId);
        variables.put("clientId", request.clientId());
        variables.put("documentPath", request.documentPath());

        // Pricing DMN input variables
        variables.put("pageCount", request.pageCount());
        variables.put("duplexPrinting", request.duplexPrinting());
        variables.put("color", request.color());
        variables.put("paperFormat", request.paperFormat()); // e.g. "A4(80g)"
        variables.put("serviceType", request.serviceType());
        variables.put("destination", request.destination());
        variables.put("clientMonthlyVolume", request.clientMonthlyVolume());
        // clientSegment is always injected so PricingServiceDelegate never sees a missing variable.
        // When absent from the request, resolve from ClientProfileService using clientId.
        String clientSegment = request.clientSegment() != null
                ? request.clientSegment()
                : clientProfileService.resolveSegment(request.clientId());
        variables.put("clientSegment", clientSegment);
        if (request.submissionChannel() != null) {
            variables.put("submissionChannel", request.submissionChannel());
        }

        // Execution mode (optional, for testing different scenarios)
        String executionMode = request.executionMode() != null ? request.executionMode() : "SUCCESSFUL";
        variables.put("executionMode", executionMode);
        if (!"SUCCESSFUL".equals(executionMode)) {
            log.info("[API] Running in execution mode: {}", executionMode);
        }

        // Start the BPMN process
        var processInstance = runtimeService.startProcessInstanceByKey(
                "postal-mail-orchestration",
                shipmentId,
                variables
        );

        log.info("[API] Started shipment saga for shipment {} - process instance {}",
                shipmentId, processInstance.getId());

        Map<String, Object> response = new HashMap<>();
        response.put("shipmentId", shipmentId);
        response.put("processInstanceId", processInstance.getId());
        response.put("status", "STARTED");

        return ResponseEntity.ok(response);
    }

    /**
     * Confirms a shipment after pricing calculation.
     * Sends the ShipmentConfirmation message to the BPMN process waiting for it.
     * This unblocks the workflow to proceed with Production → Shipping → Billing.
     *
     * @param request Confirmation details including shipmentId and processInstanceId
     * @return Response indicating whether confirmation was successful
     */
    @PostMapping("/confirm")
    public ResponseEntity<Map<String, Object>> confirmShipment(@RequestBody ConfirmationRequest request) {
        log.info("[API] Confirming shipment {} (process instance: {})",
                request.shipmentId(), request.processInstanceId());

        try {
            // Send the PostalMailConfirmation message to unblock Event_WaitConfirmation
            runtimeService.createMessageCorrelation("PostalMailConfirmation")
                    .processInstanceId(request.processInstanceId())
                    .setVariable("confirmedBy", request.confirmedBy())
                    .setVariable("confirmationTime", System.currentTimeMillis())
                    .correlate();

            log.info("[API] Confirmation message sent successfully for shipment {}",
                    request.shipmentId());

            Map<String, Object> response = new HashMap<>();
            response.put("shipmentId", request.shipmentId());
            response.put("processInstanceId", request.processInstanceId());
            response.put("status", "CONFIRMED");
            response.put("message", "Shipment confirmed and proceeding to production");

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("[API] Failed to confirm shipment {} (process: {}): {}",
                    request.shipmentId(), request.processInstanceId(), e.getMessage());

            // Check if process is already completed
            HistoricProcessInstance historicProcess = historyService
                    .createHistoricProcessInstanceQuery()
                    .processInstanceId(request.processInstanceId())
                    .singleResult();

            if (historicProcess != null && historicProcess.getEndTime() != null) {
                String endEventName = findEndEventName(request.processInstanceId());
                log.info("[API] Process instance {} is already completed with end event: {}",
                        request.processInstanceId(), endEventName);

                Map<String, Object> response = new HashMap<>();
                response.put("shipmentId", request.shipmentId());
                response.put("processInstanceId", request.processInstanceId());
                response.put("status", "COMPLETED");
                response.put("endEvent", endEventName);
                response.put("message", "Process already completed with end event: " + endEventName);

                return ResponseEntity.ok(response);
            }

            // Process not waiting for confirmation
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("shipmentId", request.shipmentId());
            errorResponse.put("processInstanceId", request.processInstanceId());
            errorResponse.put("status", "ERROR");
            errorResponse.put("message", "Failed to send confirmation: " + e.getMessage());

            return ResponseEntity.badRequest().body(errorResponse);
        }
    }

    /**
     * Find the End Event that completed the process.
     * Queries the BPMN diagram to find which end event was reached.
     */
    private String findEndEventName(String processInstanceId) {
        // Query for all activities executed in the process
        var activities = historyService
                .createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .finished()
                .orderByHistoricActivityInstanceEndTime()
                .asc()
                .list();

        if (activities.isEmpty()) {
            return "UNKNOWN";
        }

        // Find the last activity that looks like an end event or error handler
        // Work backwards to find the final event
        for (int i = activities.size() - 1; i >= 0; i--) {
            var activity = activities.get(i);
            String activityName = activity.getActivityName();

            // Look for activities ending with "End" or "Failed" or similar patterns
            if (activityName != null) {
                if (activityName.startsWith("End_") ||
                    activityName.contains("Failed") ||
                    activityName.contains("Expired") ||
                    activityName.contains("Success")) {
                    return activityName;
                }
            }
        }

        // If no end event found, return the name of the last executed activity
        if (!activities.isEmpty()) {
            String lastActivityName = activities.get(activities.size() - 1).getActivityName();
            return lastActivityName != null ? lastActivityName : "UNKNOWN";
        }

        return "UNKNOWN";
    }

    // ========================================
    // Request DTOs
    // ========================================

    /**
     * Request DTO for initiating a new courier shipment with all pricing parameters.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ShipmentRequest(
            String clientId,
            String documentPath,
            Integer pageCount,
            Boolean duplexPrinting,
            String color,
            String paperFormat,        // merged: "A4(80g)"|"A4(90g)"|"A4(120g)"|"A3(80g)"|"A3(90g)"|"A3(120g)"
            String serviceType,        // "Rapide"|"Standard"|"Economique"|"Certifié"|"Suivi"|"Electronique"
            String destination,
            Integer clientMonthlyVolume,
            String clientSegment,      // Optional: "Particulier"|"PME"|"GrandCompte"|"Administration"
            String submissionChannel,  // Optional: "API"|"Portail"|"Batch"
            String executionMode
    ) {}

    /**
     * Simulates an incident (for demo purposes only).
     * Allows triggering an incident at any point during the workflow.
     *
     * @param processInstanceId The process instance to trigger the incident on
     * @param request Request with incident type
     * @return Response indicating incident was triggered
     */
    @PostMapping("/{processInstanceId}/trigger-incident")
    public ResponseEntity<Map<String, Object>> triggerIncident(
            @PathVariable String processInstanceId,
            @RequestBody IncidentRequest request) {
        log.warn("[API] Triggering INCIDENT on process instance {} - type: {}",
                processInstanceId, request.incidentType());

        try {
            // Get the process instance
            var processInstance = runtimeService
                    .createProcessInstanceQuery()
                    .processInstanceId(processInstanceId)
                    .singleResult();

            if (processInstance == null) {
                return ResponseEntity.status(404)
                        .body(Map.of("error", "Process instance not found"));
            }

            // Set incident variables
            String errorCode, errorMessage, failedService;
            switch (request.incidentType()) {
                case "PRICING_FAILURE":
                    errorCode = "PRICING_ERROR";
                    errorMessage = "Simulated pricing failure - Invalid tariff rule";
                    failedService = "Pricing";
                    break;
                case "PRODUCTION_FAILURE":
                    errorCode = "CALL_KO";
                    errorMessage = "Simulated production failure - PDF validation failed";
                    failedService = "Production";
                    break;
                case "BILLING_FAILURE":
                    errorCode = "CALL_KO";
                    errorMessage = "Simulated billing failure - Database error";
                    failedService = "Billing";
                    break;
                case "SHIPPING_FAILURE":
                    errorCode = "CALL_KO";
                    errorMessage = "Simulated shipping failure - Carrier unavailable";
                    failedService = "Shipping";
                    break;
                default:
                    return ResponseEntity.badRequest()
                            .body(Map.of("error", "Unknown incident type: " + request.incidentType()));
            }

            // Set error variables to trigger the boundary error event
            runtimeService.setVariable(processInstanceId, "_errorCode", errorCode);
            runtimeService.setVariable(processInstanceId, "_errorMessage", errorMessage);
            runtimeService.setVariable(processInstanceId, "incidentSimulated", true);
            runtimeService.setVariable(processInstanceId, "simulatedErrorCode", request.incidentType());
            runtimeService.setVariable(processInstanceId, "failedService", failedService);
            runtimeService.setVariable(processInstanceId, "processStatus", "INCIDENT");

            log.warn("[API] INCIDENT TRIGGERED - shipment: {}, type: {}, process: {}",
                    runtimeService.getVariable(processInstanceId, "shipmentId"),
                    request.incidentType(),
                    processInstanceId);

            Map<String, Object> response = new HashMap<>();
            response.put("processInstanceId", processInstanceId);
            response.put("incidentType", request.incidentType());
            response.put("errorCode", errorCode);
            response.put("errorMessage", errorMessage);
            response.put("status", "INCIDENT_TRIGGERED");
            response.put("message", "Incident has been triggered for demo purposes");

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("[API] Failed to trigger incident on process {}: {}",
                    processInstanceId, e.getMessage(), e);
            return ResponseEntity.status(500)
                    .body(Map.of("error", "Failed to trigger incident: " + e.getMessage()));
        }
    }

    /**
     * Query incidents (processes in INCIDENT status).
     * Used to show incidents to the demo audience.
     *
     * @return List of processes with INCIDENT status
     */
    @GetMapping("/incidents")
    public ResponseEntity<Map<String, Object>> getIncidents() {
        log.debug("[API] Fetching all incidents");

        try {
            var incidents = runtimeService
                    .createProcessInstanceQuery()
                    .variableValueEquals("processStatus", "INCIDENT")
                    .list();

            Map<String, Object> response = new HashMap<>();
            response.put("count", incidents.size());
            response.put("incidents", incidents.stream().map(pi -> {
                Map<String, Object> incident = new HashMap<>();
                incident.put("processInstanceId", pi.getId());
                incident.put("businessKey", pi.getBusinessKey()); // shipmentId as business key

                incident.put("shipmentId", runtimeService.getVariable(pi.getId(), "incident_shipmentId"));
                incident.put("clientId", runtimeService.getVariable(pi.getId(), "incident_clientId"));
                incident.put("documentPath", runtimeService.getVariable(pi.getId(), "incident_documentPath"));

                incident.put("incidentSummary", runtimeService.getVariable(pi.getId(), "incidentSummary"));

                // Error details
                incident.put("errorCode", runtimeService.getVariable(pi.getId(), "errorCode"));
                incident.put("errorMessage", runtimeService.getVariable(pi.getId(), "errorMessage"));
                incident.put("errorTimestamp", runtimeService.getVariable(pi.getId(), "errorTimestamp"));
                incident.put("errorSeverity", runtimeService.getVariable(pi.getId(), "errorSeverity"));
                incident.put("errorTask", runtimeService.getVariable(pi.getId(), "errorTask"));

                // Service context
                incident.put("failedService", runtimeService.getVariable(pi.getId(), "failedService"));
                incident.put("incidentType", runtimeService.getVariable(pi.getId(), "incidentType"));

                return incident;
            }).toList());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("[API] Failed to fetch incidents: {}", e.getMessage());
            return ResponseEntity.status(500)
                    .body(Map.of("error", "Failed to fetch incidents: " + e.getMessage()));
        }
    }

    /**
     * Diagnostic endpoint to check jobs and real incidents for a process.
     *
     * @param processInstanceId Process instance ID to diagnose
     * @return Diagnostic information about jobs and incidents
     */
    @GetMapping("/{processInstanceId}/diagnose")
    public ResponseEntity<Map<String, Object>> diagnoseProcess(@PathVariable String processInstanceId) {
        log.info("[DIAGNOSTIC] Diagnosing process: {}", processInstanceId);

        try {
            Map<String, Object> response = new HashMap<>();
            response.put("processInstanceId", processInstanceId);

            // Check if process exists
            var processInstance = runtimeService
                    .createProcessInstanceQuery()
                    .processInstanceId(processInstanceId)
                    .singleResult();

            response.put("processActive", processInstance != null && !processInstance.isEnded());

            // Check jobs (including failed jobs)
            var jobs = managementService.createJobQuery()
                    .processInstanceId(processInstanceId)
                    .list();

            response.put("jobCount", jobs.size());
            response.put("jobs", jobs.stream().map(job -> Map.of(
                    "id", job.getId(),
                    "retries", job.getRetries(),
                    "exceptionMessage", job.getExceptionMessage() != null ? job.getExceptionMessage() : "none",
                    "duedate", job.getDuedate() != null ? job.getDuedate().toString() : "none"
            )).toList());

            // Check for real Camunda incidents
            var incidents = runtimeService.createIncidentQuery()
                    .processInstanceId(processInstanceId)
                    .list();

            response.put("incidentCount", incidents.size());
            response.put("realIncidents", incidents.stream().map(inc -> Map.of(
                    "id", inc.getId(),
                    "type", inc.getIncidentType(),
                    "message", inc.getIncidentMessage() != null ? inc.getIncidentMessage() : "none",
                    "activityId", inc.getActivityId() != null ? inc.getActivityId() : "none",
                    "timestamp", inc.getIncidentTimestamp() != null ? inc.getIncidentTimestamp().toString() : "none"
            )).toList());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("[DIAGNOSTIC] Failed to diagnose process {}: {}", processInstanceId, e.getMessage(), e);
            return ResponseEntity.status(500)
                    .body(Map.of("error", "Failed to diagnose: " + e.getMessage()));
        }
    }

    /**
     * Starts the REAL shipment workflow with request pricing that will fail (incident demo).
     * Uses the MAIN postal-mail-orchestration process with executionMode=INCIDENT_DEMO.
     * The Request Pricing task (ServiceTask) will throw an exception for incident simulation.
     * Shows incident in the actual business process diagram for impressive client demo.
     *
     * @param shipmentId Optional shipment ID for demo context
     * @return Response with processInstanceId
     */
    @PostMapping("/demo-incident")
    public ResponseEntity<Map<String, Object>> createDemoIncident(
            @RequestParam(required = false, defaultValue = "DEMO-INCIDENT") String shipmentId) {

        log.info("[DEMO-INCIDENT] Starting REAL workflow incident demo for shipment: {}", shipmentId);

        try {
            // Prepare realistic shipment variables (same as /start endpoint)
            Map<String, Object> variables = new HashMap<>();
            variables.put("shipmentId", shipmentId);
            variables.put("clientId", "CLIENT-DEMO-INCIDENT");
            variables.put("documentPath", "/docs/demo-incident.pdf");

            // Realistic pricing parameters
            variables.put("pageCount", 10);
            variables.put("duplexPrinting", true);
            variables.put("color", "N&B");
            variables.put("paperFormat", "A4(80g)");
            variables.put("serviceType", "Standard");
            variables.put("destination", "France");
            variables.put("clientMonthlyVolume", 500);
            variables.put("clientSegment", "PME");

            // CRITICAL: Set executionMode to trigger failingDelegate on pricing task
            variables.put("executionMode", "INCIDENT_DEMO");

            // Start the MAIN postal mail orchestration process
            // The pricing task will use conditional expression to route to failingDelegate
            ProcessInstance processInstance = runtimeService.startProcessInstanceByKey(
                    "postal-mail-orchestration",
                    shipmentId,
                    variables
            );

            log.info("[DEMO-INCIDENT] Started MAIN workflow process: {}", processInstance.getId());
            log.info("[DEMO-INCIDENT] Request Pricing task will fail → retry in 5s → incident created on MAIN business process diagram");

            Map<String, Object> response = new HashMap<>();
            response.put("processInstanceId", processInstance.getId());
            response.put("shipmentId", shipmentId);
            response.put("status", "PROCESS_STARTED");
            response.put("message", "Workflow principal lancé en mode incident - l'incident apparaîtra sur 'Request Pricing' (~10 secondes)");
            response.put("processDefinition", "postal-mail-orchestration");
            response.put("executionMode", "INCIDENT_DEMO");
            response.put("incidentTask", "Request Pricing");

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("[DEMO-INCIDENT] Failed to start process: {}", e.getMessage(), e);
            return ResponseEntity.status(500)
                    .body(Map.of("error", "Failed to start process: " + e.getMessage()));
        }
    }

    /**
     * Request DTO for confirming a shipment after client validation.
     */
    public record ConfirmationRequest(
            String shipmentId,
            String processInstanceId,
            String confirmedBy
    ) {}

    /**
     * Request DTO for triggering an incident (demo purposes).
     */
    public record IncidentRequest(
            String incidentType  // PRICING_FAILURE, PRODUCTION_FAILURE, BILLING_FAILURE, SHIPPING_FAILURE
    ) {}
}
