package io.orqueio.example.postalhub.billing.repository;

import io.orqueio.example.postalhub.billing.domain.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Invoice entity.
 */
@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    /**
     * Finds an invoice by its unique reference.
     */
    Optional<Invoice> findByReference(String reference);

    /**
     * Finds all invoices for a given client.
     */
    List<Invoice> findByClientId(String clientId);

    /**
     * Finds an invoice associated with a specific shipment.
     */
    Optional<Invoice> findByShipmentId(String shipmentId);

    /**
     * Finds all invoices with a specific status.
     */
    List<Invoice> findByStatus(Invoice.InvoiceStatus status);
}
