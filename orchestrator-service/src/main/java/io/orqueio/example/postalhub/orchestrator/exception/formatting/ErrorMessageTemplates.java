package io.orqueio.example.postalhub.orchestrator.exception.formatting;

/**
 * Centralized repository of error message templates.
 *
 * <p>All error message templates are defined here with named placeholders
 * for consistency and maintainability. This allows teams to:
 * <ul>
 *   <li>See all error messages in one place</li>
 *   <li>Ensure consistent formatting across delegates</li>
 *   <li>Easily update messages without touching delegate code</li>
 *   <li>Support future i18n if needed</li>
 * </ul>
 *
 * <p>Template format uses named placeholders: {shipmentId}, {clientId}, {message}, etc.
 *
 * @author OrqueIO Team
 * @version 1.0
 */
public class ErrorMessageTemplates {

    // ===================================================================
    // Context Templates (Standard Format)
    // ===================================================================

    /**
     * Standard context prefix for all errors: [shipmentId=XXX, clientId=YYY]
     */
    public static final String CONTEXT_PREFIX = "[shipmentId={shipmentId}, clientId={clientId}]";

    /**
     * Extended context prefix including document path
     */
    public static final String CONTEXT_PREFIX_EXTENDED = "[shipmentId={shipmentId}, clientId={clientId}, documentPath={documentPath}]";

    /**
     * Standard error template: [context] message
     */
    public static final String STANDARD_ERROR = CONTEXT_PREFIX + " {message}";

    /**
     * Extended error template: [context with document] message
     */
    public static final String EXTENDED_ERROR = CONTEXT_PREFIX_EXTENDED + " {message}";

    // ===================================================================
    // Validation Error Templates
    // ===================================================================

    public static final String VALIDATION_DOCUMENT_PATH_REQUIRED =
            STANDARD_ERROR.replace("{message}", "Document path is required");

    public static final String VALIDATION_CLIENT_ID_REQUIRED =
            STANDARD_ERROR.replace("{message}", "Client ID is required");

    public static final String VALIDATION_INVALID_PDF =
            STANDARD_ERROR.replace("{message}", "Document validation failed: Invalid PDF format");

    public static final String VALIDATION_PAGE_COUNT_INVALID =
            STANDARD_ERROR.replace("{message}", "Number of pages must be greater than 0");

    public static final String VALIDATION_PAPER_FORMAT_REQUIRED =
            STANDARD_ERROR.replace("{message}", "Paper format is required (A4 or A3)");

    public static final String VALIDATION_DESTINATION_REQUIRED =
            STANDARD_ERROR.replace("{message}", "Destination is required");

    // ===================================================================
    // Pricing Error Templates
    // ===================================================================

    public static final String PRICING_CLIENT_SEGMENT_MISSING =
            STANDARD_ERROR.replace("{message}",
                    "Variable de processus 'clientSegment' absente (processInstance={processInstanceId}). " +
                    "PostalSendingController doit résoudre et injecter clientSegment avant de démarrer le processus.");

    public static final String PRICING_VARIABLE_MISSING =
            STANDARD_ERROR.replace("{message}", "Required process variable '{variableName}' is missing from BPMN context");

    public static final String PRICING_VARIABLE_INVALID_INTEGER =
            STANDARD_ERROR.replace("{message}", "Process variable '{variableName}' is not a valid integer: '{value}'");

    public static final String PRICING_VARIABLE_UNEXPECTED_TYPE =
            STANDARD_ERROR.replace("{message}", "Process variable '{variableName}' has unexpected type: {actualType}");

    public static final String PRICING_BUSINESS_RULE_VIOLATION =
            STANDARD_ERROR.replace("{message}", "{errorCode} — {errorMessage}");

    public static final String PRICING_TECHNICAL_ERROR =
            STANDARD_ERROR.replace("{message}", "Erreur interne pricing: {errorDetails}");

    // ===================================================================
    // Demo/Simulation Error Templates
    // ===================================================================

    public static final String DEMO_FETCH_DOCUMENT_FAILURE =
            EXTENDED_ERROR.replace("{message}", "DEMO: Simulated fetch-document failure for incident demonstration");

    public static final String DEMO_DELEGATE_FAILURE =
            STANDARD_ERROR.replace("{message}", "DEMO: Simulated delegate failure for incident demonstration");

    public static final String DEMO_PRICING_FAILURE =
            STANDARD_ERROR.replace("{message}", "Simulated pricing failure for demo purposes");

    public static final String DEMO_PRODUCTION_FAILURE =
            STANDARD_ERROR.replace("{message}", "Simulated production service failure (e.g., PDF validation failed)");

    public static final String DEMO_BILLING_FAILURE =
            STANDARD_ERROR.replace("{message}", "Simulated billing service failure (e.g., database error)");

    public static final String DEMO_SHIPPING_FAILURE =
            STANDARD_ERROR.replace("{message}", "Simulated shipping service failure (e.g., carrier unavailable)");

    // ===================================================================
    // Helper Methods for Common Patterns
    // ===================================================================

    /**
     * Formats a standard error message with shipmentId and clientId context.
     *
     * @param shipmentId the shipment ID
     * @param clientId the client ID
     * @param message the error message
     * @return formatted error message
     */
    public static String standardError(String shipmentId, String clientId, String message) {
        return MessageTemplate.format(STANDARD_ERROR,
                "shipmentId", shipmentId != null ? shipmentId : "UNKNOWN",
                "clientId", clientId != null ? clientId : "UNKNOWN",
                "message", message);
    }

    /**
     * Formats an extended error message with shipmentId, clientId, and documentPath context.
     *
     * @param shipmentId the shipment ID
     * @param clientId the client ID
     * @param documentPath the document path
     * @param message the error message
     * @return formatted error message
     */
    public static String extendedError(String shipmentId, String clientId, String documentPath, String message) {
        return MessageTemplate.format(EXTENDED_ERROR,
                "shipmentId", shipmentId != null ? shipmentId : "UNKNOWN",
                "clientId", clientId != null ? clientId : "UNKNOWN",
                "documentPath", documentPath,
                "message", message);
    }
}
