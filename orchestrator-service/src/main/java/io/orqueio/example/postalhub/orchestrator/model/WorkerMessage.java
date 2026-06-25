package io.orqueio.example.postalhub.orchestrator.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Generic message sent to worker services via Kafka command topics.
 * Contains correlation information and the action to perform.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkerMessage {

    /**
     * Unique message ID for idempotency (prevents duplicate processing on retries).
     */
    @JsonProperty("messageId")
    private String messageId;

    /**
     * Process instance ID for correlation with OrqueIO process.
     */
    @JsonProperty("correlationId")
    private String correlationId;

    /**
     * Action to perform: EXECUTE or COMPENSATE.
     */
    @JsonProperty("action")
    private String action;

    /**
     * Business payload as JSON string.
     */
    @JsonProperty("payload")
    private String payload;
}
