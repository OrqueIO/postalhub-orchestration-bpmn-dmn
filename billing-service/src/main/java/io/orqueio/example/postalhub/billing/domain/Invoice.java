package io.orqueio.example.postalhub.billing.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Invoice entity representing an invoice in the billing system.
 */
@Entity
@Table(name = "invoices")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reference;

    @Column(nullable = false)
    private String clientId;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status;

    private String shipmentId;

    private String description;

    /**
     * Creates a new invoice with default values.
     */
    public Invoice(String reference, String clientId, BigDecimal amount, String shipmentId) {
        this.reference = reference;
        this.clientId = clientId;
        this.amount = amount;
        this.shipmentId = shipmentId;
        this.createdAt = LocalDateTime.now();
        this.status = InvoiceStatus.PENDING;
    }

    /**
     * Status of an invoice in the billing workflow.
     */
    public enum InvoiceStatus {
        PENDING,
        SENT,
        PAID,
        CANCELLED
    }
}
