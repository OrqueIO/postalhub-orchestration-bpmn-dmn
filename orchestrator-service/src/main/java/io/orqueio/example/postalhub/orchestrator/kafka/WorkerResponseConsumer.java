package io.orqueio.example.postalhub.orchestrator.kafka;

import io.orqueio.bpm.engine.RuntimeService;
import io.orqueio.example.postalhub.orchestrator.config.KafkaTopics;
import io.orqueio.example.postalhub.orchestrator.model.WorkerResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes worker responses from reply topics and correlates them
 * back to the OrqueIO process instance waiting for the response.
 * Uses ResponseBuffer for race condition handling.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WorkerResponseConsumer {

    private final RuntimeService runtimeService;
    private final ResponseBuffer responseBuffer;

    @KafkaListener(topics = KafkaTopics.PRODUCTION_REPLY, groupId = "orchestrator-service")
    public void onProductionReply(WorkerResponse response) {
        handleResponse("PRODUCTION", response);
    }

    @KafkaListener(topics = KafkaTopics.SHIPPING_REPLY, groupId = "orchestrator-service")
    public void onShippingReply(WorkerResponse response) {
        handleResponse("SHIPPING", response);
    }

    @KafkaListener(topics = KafkaTopics.BILLING_REPLY, groupId = "orchestrator-service")
    public void onBillingReply(WorkerResponse response) {
        handleResponse("BILLING", response);
    }

    // Archive listener commented out - Phase 2 feature
    // @KafkaListener(topics = KafkaTopics.ARCHIVE_REPLY, groupId = "orchestrator-service")
    // public void onArchiveReply(WorkerResponse response) {
    //     handleResponse("ARCHIVE", response);
    // }

    private void handleResponse(String serviceName, WorkerResponse response) {
        log.info("[SAGA] Received {} response: {} - {}",
                serviceName, response.isSuccess() ? "SUCCESS" : "FAILURE", response.getMessage());

        String messageName = response.isSuccess() ? "EXECUTE_OK" : "CALL_KO";

        int maxRetries = 5;
        int retryDelayMs = 100;
        Exception lastException = null;

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                var correlation = runtimeService.createMessageCorrelation(messageName)
                        .processInstanceId(response.getCorrelationId())
                        .setVariable("workerResponse", response.getMessage())
                        .setVariable("workerSuccess", response.isSuccess());

                // Set error variables for ErrorHandler when service fails
                if (!response.isSuccess()) {
                    correlation.setVariable("_errorCode", "CALL_KO");
                    correlation.setVariable("_errorMessage", response.getMessage());
                    correlation.setVariable("failedService", serviceName);
                    log.debug("[SAGA] Setting error variables: errorCode=CALL_KO, failedService={}", serviceName);
                }

                correlation.correlate();

                log.debug("[SAGA] Correlated message {} to process {} (attempt {})",
                        messageName, response.getCorrelationId(), attempt);
                return;

            } catch (Exception e) {
                lastException = e;
                if (attempt < maxRetries) {
                    log.debug("[SAGA] Correlation failed for process {} (attempt {}/{}), retrying...",
                            response.getCorrelationId(), attempt, maxRetries);
                    try {
                        Thread.sleep(retryDelayMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        log.debug("[SAGA] Process {} not ready after {} attempts, buffering response",
                response.getCorrelationId(), maxRetries);
        responseBuffer.buffer(response);
    }
}
