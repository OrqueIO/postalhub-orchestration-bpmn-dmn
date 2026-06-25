package io.orqueio.example.postalhub.orchestrator.delegate;

import io.orqueio.bpm.engine.delegate.BpmnError;
import io.orqueio.bpm.engine.delegate.DelegateExecution;
import io.orqueio.bpm.engine.delegate.JavaDelegate;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ErrorMessageTemplates;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ExceptionFormatter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Delegate responsible for validating document metadata and business rules
 * before processing the postal shipment.
 *
 * Validation rules:
 * - Document path must be provided
 * - Client ID must be provided
 * - Simulates validation failures for demo purposes (invalid.pdf)
 */
@Slf4j
@Component("documentValidator")
public class DocumentValidatorDelegate implements JavaDelegate {

    @Override
    public void execute(DelegateExecution execution) throws Exception {
        String shipmentId = (String) execution.getVariable("shipmentId");
        String clientId = (String) execution.getVariable("clientId");
        String documentPath = (String) execution.getVariable("documentPath");

        log.info("[VALIDATION] Validating document for shipment {} - client {}", shipmentId, clientId);

        // Validate required fields
        if (documentPath == null || documentPath.trim().isEmpty()) {
            log.error("[VALIDATION] Document path is null or empty for shipment {}", shipmentId);

            String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                    ErrorMessageTemplates.VALIDATION_DOCUMENT_PATH_REQUIRED);
            throw new BpmnError("VALIDATION_KO", errorMessage);
        }

        if (clientId == null || clientId.trim().isEmpty()) {
            log.error("[VALIDATION] Client ID is null or empty for shipment {}", shipmentId);

            String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                    ErrorMessageTemplates.VALIDATION_CLIENT_ID_REQUIRED);
            throw new BpmnError("VALIDATION_KO", errorMessage);
        }

        // Simulate validation failure for demo (documents with "invalid" in path)
        if (documentPath.toLowerCase().contains("invalid")) {
            log.error("[VALIDATION] Document validation failed for shipment {}: Invalid PDF format", shipmentId);
            throw new BpmnError("VALIDATION_KO", "Document validation failed: Invalid PDF format");
        }

        // Validate DMN input parameters
        validateDmnInputs(execution, shipmentId);

        // Validation successful
        execution.setVariable("validationStatus", "OK");
        log.info("[VALIDATION] Document validated successfully for shipment {}", shipmentId);
    }

    private void validateDmnInputs(DelegateExecution execution, String shipmentId) throws BpmnError {
        Integer pageCount = (Integer) execution.getVariable("pageCount");
        String paperFormat = (String) execution.getVariable("paperFormat");
        String destination = (String) execution.getVariable("destination");

        if (pageCount == null || pageCount <= 0) {
            log.error("[VALIDATION] Invalid pageCount for shipment {}: {}", shipmentId, pageCount);
            // Modern approach: use predefined template
            String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                    ErrorMessageTemplates.VALIDATION_PAGE_COUNT_INVALID);
            throw new BpmnError("VALIDATION_KO", errorMessage);
        }

        if (paperFormat == null || paperFormat.trim().isEmpty()) {
            log.error("[VALIDATION] Paper format not provided for shipment {}", shipmentId);
            // Modern approach: use predefined template
            String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                    ErrorMessageTemplates.VALIDATION_PAPER_FORMAT_REQUIRED);
            throw new BpmnError("VALIDATION_KO", errorMessage);
        }

        if (destination == null || destination.trim().isEmpty()) {
            log.error("[VALIDATION] Destination not provided for shipment {}", shipmentId);
            // Modern approach: use predefined template
            String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                    ErrorMessageTemplates.VALIDATION_DESTINATION_REQUIRED);
            throw new BpmnError("VALIDATION_KO", errorMessage);
        }

        log.debug("[VALIDATION] DMN input parameters validated for shipment {}", shipmentId);
    }
}
