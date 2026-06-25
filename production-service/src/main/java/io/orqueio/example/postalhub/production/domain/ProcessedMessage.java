package io.orqueio.example.postalhub.production.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Entity to track processed messages for idempotency.
 * Ensures that duplicate messages (from Kafka retries) are not processed twice.
 */
@Entity
@Table(name = "processed_messages")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessedMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 36)
    private String messageId;

    @Column(nullable = false, length = 50)
    private String shipmentId;

    @Column(nullable = false, length = 20)
    private String action; // EXECUTE, COMPENSATE

    @Column(nullable = false)
    private Boolean success;

    @Column(length = 500)
    private String result; // Success message or error message

    @Column(nullable = false, columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    private LocalDateTime processedAt;
}
