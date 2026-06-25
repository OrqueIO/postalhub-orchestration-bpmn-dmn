package io.orqueio.example.postalhub.orchestrator.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response message received from worker services via Kafka reply topics.
 * Indicates success or failure of the requested action.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkerResponse {

    /**
     * Process instance ID for correlation.
     */
    @JsonProperty("correlationId")
    private String correlationId;

    /**
     * True if action succeeded, false otherwise.
     */
    @JsonProperty("success")
    private boolean success;

    /**
     * Descriptive message about the result.
     */
    @JsonProperty("message")
    private String message;
}
