package io.orqueio.example.postalhub.billing.service;

import io.orqueio.example.postalhub.billing.domain.Invoice;
import io.orqueio.example.postalhub.billing.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Service layer for managing invoices in the billing system.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BillingService {

    private final InvoiceRepository invoiceRepository;

    /**
     * Creates a new invoice.
     *
     * @param reference  Unique reference for the invoice
     * @param clientId   Client identifier
     * @param amount     Invoice amount
     * @param shipmentId Associated shipment identifier
     * @return The created invoice
     */
    @Transactional
    public Invoice createInvoice(String reference, String clientId, BigDecimal amount, String shipmentId) {
        log.info("[BILLING] Creating invoice {} for client {} - Amount: {} EUR",
                reference, clientId, amount);

        // Check if invoice already exists
        if (invoiceRepository.findByReference(reference).isPresent()) {
            throw new InvoiceAlreadyExistsException("Invoice with reference " + reference + " already exists");
        }

        Invoice invoice = new Invoice(reference, clientId, amount, shipmentId);
        invoice.setDescription("postal shipment service - " + shipmentId);

        Invoice saved = invoiceRepository.save(invoice);
        log.info("[BILLING] Invoice created successfully with ID {}", saved.getId());

        return saved;
    }

    /**
     * Retrieves an invoice by reference.
     */
    public Optional<Invoice> findByReference(String reference) {
        return invoiceRepository.findByReference(reference);
    }

    /**
     * Retrieves all invoices for a client.
     */
    public List<Invoice> findByClientId(String clientId) {
        return invoiceRepository.findByClientId(clientId);
    }

    /**
     * Retrieves an invoice by shipment ID.
     */
    public Optional<Invoice> findByShipmentId(String shipmentId) {
        return invoiceRepository.findByShipmentId(shipmentId);
    }

    /**
     * Updates the status of an invoice.
     */
    @Transactional
    public Invoice updateStatus(String reference, Invoice.InvoiceStatus newStatus) {
        Invoice invoice = invoiceRepository.findByReference(reference)
                .orElseThrow(() -> new InvoiceNotFoundException("Invoice not found: " + reference));

        invoice.setStatus(newStatus);
        Invoice updated = invoiceRepository.save(invoice);

        log.info("[BILLING] Invoice {} status updated to {}", reference, newStatus);
        return updated;
    }

    /**
     * Cancels an invoice by shipment ID (compensation action).
     */
    @Transactional
    public void cancelInvoiceByShipment(String shipmentId) {
        log.info("[BILLING-SERVICE] Cancelling invoice for shipment {}", shipmentId);

        Optional<Invoice> invoice = invoiceRepository.findByShipmentId(shipmentId);

        if (invoice.isPresent()) {
            Invoice inv = invoice.get();
            inv.setStatus(Invoice.InvoiceStatus.CANCELLED);
            invoiceRepository.save(inv);
            log.info("[BILLING-SERVICE] Invoice {} cancelled (status: CANCELLED)",
                    inv.getReference());
        } else {
            log.warn("[BILLING-SERVICE] No invoice found for shipment {} - Nothing to cancel",
                    shipmentId);
        }
    }

    /**
     * Exception thrown when an invoice already exists.
     */
    public static class InvoiceAlreadyExistsException extends RuntimeException {
        public InvoiceAlreadyExistsException(String message) {
            super(message);
        }
    }

    /**
     * Exception thrown when an invoice is not found.
     */
    public static class InvoiceNotFoundException extends RuntimeException {
        public InvoiceNotFoundException(String message) {
            super(message);
        }
    }
}
