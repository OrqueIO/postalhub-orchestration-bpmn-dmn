package io.orqueio.example.postalhub.orchestrator.exception.handler;

import io.orqueio.bpm.engine.delegate.DelegateExecution;
import io.orqueio.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * REFACTORED: Centralized error handler for postal-mail-orchestration process.
 *
 * <p>This delegate is called by all error boundary events in the BPMN process,
 * providing a single point of control for:
 * <ul>
 *   <li>Error logging with contextual information</li>
 *   <li>Error tracking and audit trail</li>
 *   <li>Notifications and alerts (extensible)</li>
 *   <li>Potential recovery/compensation logic</li>
 * </ul>
 *
 * <p>Called from: Task_HandleError
 * <p>Predecessors: All error boundary events (validation, pricing, timeout, services)
 * <p>Successor: End_ProcessFailed
 *
 * <p>Benefits of centralized error handling:
 * <ul>
 *   <li>Single point to modify error behavior</li>
 *   <li>Consistent logging format across all error types</li>
 *   <li>Easy to add notifications/alerts in one place</li>
 *   <li>Reduces BPMN diagram clutter</li>
 *   <li>Improves maintainability</li>
 * </ul>
 *
 * @author Claude Code
 * @version 1.0 (Refactored from original distributed error handling)
 */
@Component("errorHandler")
public class ErrorHandler implements JavaDelegate {

  private static final Logger logger = LoggerFactory.getLogger(ErrorHandler.class);

  /**
   * Executes centralized error handling logic.
   *
   * <p>Process Variables Used:
   * <ul>
   *   <li><code>_errorCode</code> - Error code from throwing delegate (e.g., VALIDATION_KO)</li>
   *   <li><code>_errorMessage</code> - Human-readable error message</li>
   *   <li><code>_errorTask</code> - Name of task that threw the error (set by process)</li>
   * </ul>
   *
   * <p>Process Variables Set:
   * <ul>
   *   <li><code>errorOccurred</code> - true (flag for downstream logic)</li>
   *   <li><code>errorCode</code> - Copy of error code for audit</li>
   *   <li><code>errorMessage</code> - Copy of error message for audit</li>
   *   <li><code>errorTimestamp</code> - Instant when error was handled</li>
   *   <li><code>errorSeverity</code> - Severity level (INFO, WARNING, ERROR, CRITICAL)</li>
   *   <li><code>errorAuditLog</code> - Full audit trail with context</li>
   *   <li><code>errorTask</code> - Task name that originated the error</li>
   * </ul>
   *
   * @param execution the delegate execution
   * @throws Exception if error handling fails critically
   */
  @Override
  public void execute(DelegateExecution execution) throws Exception {
    // Extract error context
    String errorCode = (String) execution.getVariable("_errorCode");
    String errorMessage = (String) execution.getVariable("_errorMessage");
    String errorTask = execution.getCurrentActivityId();

    // Check if this is a simulated incident for demo purposes
    Boolean incidentSimulated = (Boolean) execution.getVariable("incidentSimulated");
    String simulatedErrorCode = (String) execution.getVariable("simulatedErrorCode");

    // Default values if not set
    if (errorCode == null) {
      errorCode = "UNKNOWN_ERROR";
    }
    if (errorMessage == null) {
      errorMessage = "No error message provided";
    }

    // Extract business context for Cockpit visibility
    String shipmentId = (String) execution.getVariable("shipmentId");
    String clientId = (String) execution.getVariable("clientId");
    String documentPath = (String) execution.getVariable("documentPath");

    // Store error info in process variables for audit trail and downstream use
    Instant errorTimestamp = Instant.now();
    execution.setVariable("errorOccurred", true);
    execution.setVariable("errorCode", errorCode);
    execution.setVariable("errorMessage", errorMessage);
    execution.setVariable("errorTimestamp", errorTimestamp);
    execution.setVariable("errorTask", errorTask);

    // CRITICAL: Expose business identifiers for Cockpit visibility
    // This allows support teams to quickly find incidents by functional ID (shipmentId)
    // instead of technical process instance ID
    if (shipmentId != null) {
      execution.setVariable("incident_shipmentId", shipmentId);
    }
    if (clientId != null) {
      execution.setVariable("incident_clientId", clientId);
    }
    if (documentPath != null) {
      execution.setVariable("incident_documentPath", documentPath);
    }

    // Create a human-readable incident summary for Cockpit
    String incidentSummary = buildIncidentSummary(shipmentId, clientId, errorCode, errorMessage);
    execution.setVariable("incidentSummary", incidentSummary);

    // Clean up temporary error variables (prefixed with _)
    execution.removeVariable("_errorCode");
    execution.removeVariable("_errorMessage");

    // CRITICAL: Mark process as INCIDENT (for demo queries)
    execution.setVariable("processStatus", "INCIDENT");
    execution.setVariable("incidentType", incidentSimulated != null && incidentSimulated ? "SIMULATED" : "REAL");

    // Detect which service failed (Production/Billing/Shipping)
    String failedService = detectFailedService(execution);
    if (failedService != null) {
      execution.setVariable("failedService", failedService);
      logger.info("Failed service detected: {}", failedService);
    }

    // Determine error severity and log accordingly
    String severity = classifyErrorSeverity(errorCode);
    execution.setVariable("errorSeverity", severity);

    // Log with appropriate level (now includes shipmentId for traceability)
    logError(errorCode, errorMessage, errorTask, severity, execution, incidentSimulated, shipmentId);

    // Build audit trail for traceability
    Map<String, Object> auditLog = buildAuditLog(execution, errorCode, errorMessage, severity);
    execution.setVariable("errorAuditLog", auditLog);

    // Send notifications if configured (extensible)
    sendNotification(execution, errorCode, errorMessage, severity);

    // Log audit trail to logger for external systems (e.g., ELK, Splunk)
    if (incidentSimulated != null && incidentSimulated) {
      logger.warn("DEMO INCIDENT - Simulated error {} for shipment {}", simulatedErrorCode, execution.getVariable("shipmentId"));
    }
    logger.info("Error audit log: {}", auditLog);
  }

  /**
   * Classifies error severity based on error code.
   *
   * <p>Severity levels:
   * <ul>
   *   <li>INFO - Non-critical, expected errors (e.g., timeout, confirmation expired)</li>
   *   <li>WARNING - Process halted but data is safe (e.g., validation failed)</li>
   *   <li>ERROR - Service failure requiring investigation</li>
   *   <li>CRITICAL - Data corruption risk or infrastructure failure</li>
   * </ul>
   *
   * @param errorCode the error code from delegate
   * @return severity level as string
   */
  private String classifyErrorSeverity(String errorCode) {
    switch (errorCode) {
      case "VALIDATION_KO":
        // Document validation failed - expected in some cases
        return "WARNING";

      case "PRICING_ERROR":
        // Pricing calculation failed - needs investigation but likely recoverable
        return "ERROR";

      case "CONFIRMATION_TIMEOUT":
        // Client didn't confirm within 48h - expected behavior
        return "INFO";

      case "SERVICE_CALL_KO":
        // Production/Billing/Shipping service failure - requires action
        return "ERROR";

      case "UNKNOWN_ERROR":
        // Unexpected error - always critical
        return "CRITICAL";

      default:
        // Unknown error code - assume error level
        return "ERROR";
    }
  }

  /**
   * Logs error with appropriate SLF4J level based on severity.
   *
   * @param errorCode the error code
   * @param errorMessage the error message
   * @param errorTask the task that originated the error
   * @param severity the severity level
   * @param execution the delegate execution
   * @param incidentSimulated whether this is a simulated incident
   * @param shipmentId the functional shipment ID for traceability
   */
  private void logError(
      String errorCode,
      String errorMessage,
      String errorTask,
      String severity,
      DelegateExecution execution,
      Boolean incidentSimulated,
      String shipmentId) {

    String incidentType = incidentSimulated != null && incidentSimulated ? "[SIMULATED] " : "";
    String shipmentInfo = shipmentId != null ? "shipment=" + shipmentId + ", " : "";
    String logMessage =
        String.format(
            "%sProcess error [%scode=%s, severity=%s, task=%s, process=%s, instance=%s]: %s",
            incidentType,
            shipmentInfo,
            errorCode,
            severity,
            errorTask,
            execution.getProcessDefinitionId(),
            execution.getProcessInstanceId(),
            errorMessage);

    switch (severity) {
      case "INFO":
        logger.info(logMessage);
        break;
      case "WARNING":
        logger.warn(logMessage);
        break;
      case "ERROR":
        logger.error(logMessage);
        break;
      case "CRITICAL":
        logger.error("CRITICAL: " + logMessage);
        break;
      default:
        logger.error(logMessage);
    }
  }

  /**
   * Builds comprehensive audit log for error tracking and compliance.
   *
   * <p>Audit log includes:
   * <ul>
   *   <li>Error details (code, message, timestamp)</li>
   *   <li>Process context (process definition, instance, correlation IDs)</li>
   *   <li>Task information (current activity, predecessor activity)</li>
   *   <li>Business data (shipmentId, clientId if available)</li>
   *   <li>Variable snapshots for debugging</li>
   * </ul>
   *
   * @param execution the delegate execution
   * @param errorCode the error code
   * @param errorMessage the error message
   * @param severity the error severity
   * @return Map containing audit log data
   */
  private Map<String, Object> buildAuditLog(
      DelegateExecution execution,
      String errorCode,
      String errorMessage,
      String severity) {

    Map<String, Object> auditLog = new LinkedHashMap<>();

    // Error details
    auditLog.put("errorCode", errorCode);
    auditLog.put("errorMessage", errorMessage);
    auditLog.put("errorSeverity", severity);
    auditLog.put("errorTimestamp", Instant.now().toString());

    // Process context
    auditLog.put("processDefinitionId", execution.getProcessDefinitionId());
    auditLog.put("processInstanceId", execution.getProcessInstanceId());
    auditLog.put("parentProcessInstanceId", execution.getParentId());

    // Task context
    auditLog.put("failingTask", execution.getCurrentActivityId());
    auditLog.put("failingTaskName", execution.getCurrentActivityName());

    // Failed service identification (Production/Billing/Shipping)
    Object failedService = execution.getVariable("failedService");
    if (failedService != null) {
      auditLog.put("failedService", failedService);
    }

    // Business context (if available)
    Object shipmentId = execution.getVariable("shipmentId");
    if (shipmentId != null) {
      auditLog.put("shipmentId", shipmentId);
    }

    Object clientId = execution.getVariable("clientId");
    if (clientId != null) {
      auditLog.put("clientId", clientId);
    }

    Object documentId = execution.getVariable("documentId");
    if (documentId != null) {
      auditLog.put("documentId", documentId);
    }

    // Variable snapshots for debugging (selective)
    Map<String, Object> contextVariables = new LinkedHashMap<>();
    contextVariables.put("pageCount", execution.getVariable("pageCount"));
    contextVariables.put("shippingMode", execution.getVariable("shippingMode"));
    contextVariables.put("destination", execution.getVariable("destination"));
    auditLog.put("context", contextVariables);

    return auditLog;
  }

  /**
   * Sends notifications for critical errors.
   *
   * <p>This is a hook for integration with notification systems:
   * <ul>
   *   <li>Email alerts for ERROR and CRITICAL</li>
   *   <li>Slack/Teams messages for CRITICAL</li>
   *   <li>PagerDuty escalation for CRITICAL</li>
   *   <li>Dashboard widgets for real-time monitoring</li>
   * </ul>
   *
   * <p>Current implementation is a stub - extend as needed.
   *
   * @param execution the delegate execution
   * @param errorCode the error code
   * @param errorMessage the error message
   * @param severity the error severity
   */
  private void sendNotification(
      DelegateExecution execution,
      String errorCode,
      String errorMessage,
      String severity) {

    // TODO: Implement notification integration
    // Example pseudocode:
    //
    // if ("CRITICAL".equals(severity)) {
    //   notificationService.sendCritical(
    //     "postal shipment Process - Critical Error",
    //     String.format("Error: %s\nMessage: %s\nProcess: %s\nInstance: %s",
    //       errorCode, errorMessage,
    //       execution.getProcessDefinitionId(),
    //       execution.getProcessInstanceId())
    //   );
    // }
    //
    // if ("ERROR".equals(severity)) {
    //   notificationService.sendError(
    //     "postal shipment Process - Error",
    //     errorMessage
    //   );
    // }

    logger.debug("Notification hook called for error: {}", errorCode);
  }

  /**
   * Builds a human-readable incident summary for Cockpit visibility.
   *
   * <p>This summary is designed to be easily scanned by support teams in Cockpit
   * to quickly identify the affected shipment and client without needing to dig
   * into process variables.
   *
   * <p>Format: "Shipment [SHIP-XXXX] | Client [CLIENT-XXXX] | Error: [CODE] - [MESSAGE]"
   *
   * @param shipmentId the functional shipment identifier
   * @param clientId the client identifier
   * @param errorCode the error code
   * @param errorMessage the error message
   * @return formatted incident summary string
   */
  private String buildIncidentSummary(
      String shipmentId,
      String clientId,
      String errorCode,
      String errorMessage) {

    StringBuilder summary = new StringBuilder();

    // Add shipment ID (most important functional key)
    if (shipmentId != null) {
      summary.append("Shipment [").append(shipmentId).append("]");
    } else {
      summary.append("Shipment [UNKNOWN]");
    }

    // Add client ID
    if (clientId != null) {
      summary.append(" | Client [").append(clientId).append("]");
    }

    // Add error code and message
    summary.append(" | Error: [").append(errorCode).append("]");
    if (errorMessage != null && !errorMessage.isEmpty()) {
      // Truncate message if too long (Cockpit display)
      String truncatedMessage = errorMessage.length() > 100
          ? errorMessage.substring(0, 97) + "..."
          : errorMessage;
      summary.append(" - ").append(truncatedMessage);
    }

    return summary.toString();
  }

  /**
   * Detects which service failed by analyzing the execution context.
   *
   * <p>Detection strategy:
   * <ol>
   *   <li>Check if failedService variable already set (simulated incidents)</li>
   *   <li>Analyze current activity ID and parent activity ID</li>
   *   <li>Pattern match against CallActivity names (CallProduction, CallBilling, CallShipping)</li>
   *   <li>Fallback: examine workerResponse message content</li>
   * </ol>
   *
   * @param execution the delegate execution
   * @return "Production", "Billing", "Shipping", or "Unknown"
   */
  private String detectFailedService(DelegateExecution execution) {
    // Check if already set (simulated incidents case)
    String existing = (String) execution.getVariable("failedService");
    if (existing != null) {
      logger.debug("failedService already set: {}", existing);
      return existing;
    }

    // Analyze activity context to detect which CallActivity failed
    String currentActivityId = execution.getCurrentActivityId();
    String currentActivityName = execution.getCurrentActivityName();

    logger.debug("Detecting failed service - currentActivityId: {}, currentActivityName: {}",
        currentActivityId, currentActivityName);

    // Pattern matching on activity IDs and names
    if (currentActivityId != null || currentActivityName != null) {
      String combined = (currentActivityId != null ? currentActivityId : "") +
                       (currentActivityName != null ? currentActivityName : "");

      if (combined.contains("Production") || combined.contains("production")) {
        logger.debug("Failed service detected from activity context: Production");
        return "Production";
      }
      if (combined.contains("Billing") || combined.contains("billing") ||
          combined.contains("Invoice")) {
        logger.debug("Failed service detected from activity context: Billing");
        return "Billing";
      }
      if (combined.contains("Shipping") || combined.contains("shipping") ||
          combined.contains("Ship")) {
        logger.debug("Failed service detected from activity context: Shipping");
        return "Shipping";
      }
    }

    // Fallback: examine workerResponse variable
    String workerResponse = (String) execution.getVariable("workerResponse");
    if (workerResponse != null) {
      String responseLower = workerResponse.toLowerCase();
      if (responseLower.contains("production") || responseLower.contains("pdf") ||
          responseLower.contains("print")) {
        logger.debug("Failed service detected from workerResponse: Production");
        return "Production";
      }
      if (responseLower.contains("billing") || responseLower.contains("invoice")) {
        logger.debug("Failed service detected from workerResponse: Billing");
        return "Billing";
      }
      if (responseLower.contains("shipping") || responseLower.contains("carrier") ||
          responseLower.contains("tracking")) {
        logger.debug("Failed service detected from workerResponse: Shipping");
        return "Shipping";
      }
    }

    // Could not determine - return Unknown
    logger.warn("Could not detect failed service from context - currentActivityId: {}, workerResponse: {}",
        currentActivityId, workerResponse);
    return "Unknown";
  }
}
