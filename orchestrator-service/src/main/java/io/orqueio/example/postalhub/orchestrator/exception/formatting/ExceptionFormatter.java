package io.orqueio.example.postalhub.orchestrator.exception.formatting;

import io.orqueio.bpm.engine.delegate.DelegateExecution;

import java.util.HashMap;
import java.util.Map;

/**
 * Utility class for formatting exceptions with functional context (shipmentId, clientId).
 *
 * <p>According to management guidelines, all exceptions thrown from delegates must include
 * functional identifiers (shipmentId, clientId) in the error message to facilitate incident
 * resolution in Cockpit by production teams.
 *
 * <p>This class provides helper methods to:
 * <ul>
 *   <li>Extract functional context from BPMN process variables</li>
 *   <li>Format error messages with modern named placeholder templates</li>
 *   <li>Standardize error message format across all delegates</li>
 * </ul>
 *
 * <p>Modern format: "[shipmentId={shipmentId}, clientId={clientId}] {message}"
 *
 * @author OrqueIO Team
 * @version 2.0 - Refactored to use MessageTemplate with named placeholders
 */
public class ExceptionFormatter {

    /**
     * Extracts functional context from the execution as a map.
     *
     * @param execution the delegate execution
     * @return map with shipmentId and clientId keys
     */
    public static Map<String, Object> extractContextMap(DelegateExecution execution) {
        Map<String, Object> context = new HashMap<>();
        String shipmentId = (String) execution.getVariable("shipmentId");
        String clientId = (String) execution.getVariable("clientId");

        context.put("shipmentId", shipmentId != null ? shipmentId : "UNKNOWN");
        context.put("clientId", clientId != null ? clientId : "UNKNOWN");

        return context;
    }

    /**
     * Extracts extended context including documentPath.
     *
     * @param execution the delegate execution
     * @return map with shipmentId, clientId, and documentPath keys
     */
    public static Map<String, Object> extractExtendedContextMap(DelegateExecution execution) {
        Map<String, Object> context = extractContextMap(execution);
        String documentPath = (String) execution.getVariable("documentPath");
        if (documentPath != null) {
            context.put("documentPath", documentPath);
        }
        return context;
    }

    /**
     * Formats an error message with functional context using modern template approach.
     *
     * <p>Format: "[shipmentId={shipmentId}, clientId={clientId}] {message}"
     *
     * @param execution the delegate execution
     * @param errorMessage the base error message
     * @return formatted error message with context
     */
    public static String formatMessage(DelegateExecution execution, String errorMessage) {
        return MessageTemplate.builder()
                .withShipmentId((String) execution.getVariable("shipmentId"))
                .withClientId((String) execution.getVariable("clientId"))
                .withMessage(errorMessage)
                .build();
    }

    /**
     * Formats an error message with functional context and template parameters.
     *
     * <p>Uses String.format for the message, then wraps with context.
     *
     * @param execution the delegate execution
     * @param messageTemplate the error message template (with %s, %d, etc.)
     * @param args the message arguments
     * @return formatted error message with context and parameters
     */
    public static String formatMessage(DelegateExecution execution, String messageTemplate, Object... args) {
        String baseMessage = String.format(messageTemplate, args);
        return formatMessage(execution, baseMessage);
    }

    /**
     * Formats an error message using a predefined template with named placeholders.
     *
     * <p>Modern approach: uses templates from ErrorMessageTemplates with named placeholders.
     *
     * @param execution the delegate execution
     * @param template the template string with {key} placeholders
     * @param additionalParams additional key-value pairs for template (varargs)
     * @return formatted error message
     */
    public static String formatWithTemplate(DelegateExecution execution, String template, Object... additionalParams) {
        Map<String, Object> context = extractContextMap(execution);

        // Add additional parameters
        for (int i = 0; i < additionalParams.length; i += 2) {
            if (i + 1 < additionalParams.length) {
                context.put(additionalParams[i].toString(), additionalParams[i + 1]);
            }
        }

        return MessageTemplate.format(template, context);
    }

    /**
     * Formats an error message with extended context (including documentPath).
     *
     * <p>Format: "[shipmentId={shipmentId}, clientId={clientId}, documentPath={documentPath}] {message}"
     *
     * @param execution the delegate execution
     * @param errorMessage the base error message
     * @return formatted error message with extended context
     */
    public static String formatExtendedMessage(DelegateExecution execution, String errorMessage) {
        return MessageTemplate.builder()
                .withTemplate(ErrorMessageTemplates.EXTENDED_ERROR)
                .withShipmentId((String) execution.getVariable("shipmentId"))
                .withClientId((String) execution.getVariable("clientId"))
                .withDocumentPath((String) execution.getVariable("documentPath"))
                .withMessage(errorMessage)
                .build();
    }

    /**
     * Extracts functional context from the execution (legacy method).
     *
     * @deprecated Use extractContextMap() instead for modern template approach
     * @param execution the delegate execution
     * @return formatted context string (e.g., "shipmentId=SHIP-XXX, clientId=CLIENT-XXX")
     */
    @Deprecated
    public static String extractContext(DelegateExecution execution) {
        String shipmentId = (String) execution.getVariable("shipmentId");
        String clientId = (String) execution.getVariable("clientId");

        return "shipmentId=" + (shipmentId != null ? shipmentId : "UNKNOWN") +
               ", clientId=" + (clientId != null ? clientId : "UNKNOWN");
    }
}
