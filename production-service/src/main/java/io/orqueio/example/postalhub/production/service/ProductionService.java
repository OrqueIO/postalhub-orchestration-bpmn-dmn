package io.orqueio.example.postalhub.production.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Business logic for document production: PDF validation and Print Approval generation.
 */
@Slf4j
@Service
public class ProductionService {

    private final Map<String, String> generatedPrintApprovals = new ConcurrentHashMap<>();

    /**
     * Validates a PDF document and generates a Print Approval.
     *
     * @param shipmentId   Unique identifier for the shipment
     * @param documentPath Path to the PDF document
     * @return The generated Print Approval identifier
     * @throws DocumentValidationException if PDF validation fails
     */
    public String validateAndGeneratePrintApproval(String shipmentId, String documentPath) {
        log.info("[PRODUCTION] Validating PDF: {} for shipment {}", documentPath, shipmentId);

        // Validate document path
        if (documentPath == null || documentPath.isEmpty()) {
            log.error("[PRODUCTION] Invalid document path for shipment {}", shipmentId);
            throw new DocumentValidationException("Document path is null or empty");
        }

        // Validate PDF file extension
        if (!documentPath.toLowerCase().endsWith(".pdf")) {
            log.error("[PRODUCTION] Invalid file format for shipment {}: must be PDF", shipmentId);
            throw new DocumentValidationException("Invalid file format: only PDF files are accepted");
        }

        // Simulate PDF structure validation (header check)
        // In production, use Apache PDFBox or iText for real validation
        if (documentPath.contains("invalid") || documentPath.contains("corrupted")) {
            log.error("[PRODUCTION] PDF validation failed for shipment {}: Invalid format or corrupted", shipmentId);
            throw new DocumentValidationException("PDF validation failed: Invalid format or corrupted file");
        }

        // Simulate PDF too large check (>50MB)
        if (documentPath.contains("large") || documentPath.contains("heavy")) {
            log.error("[PRODUCTION] PDF too large for shipment {}: exceeds 50MB limit", shipmentId);
            throw new DocumentValidationException("PDF file too large: maximum size is 50MB");
        }

        // Simulate password-protected PDF check
        if (documentPath.contains("protected") || documentPath.contains("encrypted")) {
            log.error("[PRODUCTION] PDF is password-protected for shipment {}", shipmentId);
            throw new DocumentValidationException("PDF is password-protected: please provide unprotected document");
        }

        // Generate Print Approval (BAT)
        String printApprovalId = "PA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        generatedPrintApprovals.put(shipmentId, printApprovalId);

        log.info("[PRODUCTION] PDF validated successfully - Print Approval {} generated for shipment {}",
                printApprovalId, shipmentId);
        return printApprovalId;
    }

    /**
     * Cancels production by removing the generated Print Approval.
     *
     * @param shipmentId The shipment identifier
     */
    public void cancelProduction(String shipmentId) {
        String printApprovalId = generatedPrintApprovals.remove(shipmentId);
        if (printApprovalId != null) {
            log.info("[PRODUCTION-COMPENSATE] Removed Print Approval {} for shipment {}", printApprovalId, shipmentId);
        } else {
            log.warn("[PRODUCTION-COMPENSATE] No Print Approval found for shipment {}", shipmentId);
        }
    }

    /**
     * Exception thrown when document validation fails.
     */
    public static class DocumentValidationException extends RuntimeException {
        public DocumentValidationException(String message) {
            super(message);
        }
    }
}
