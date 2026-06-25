package io.orqueio.example.postalhub.production.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.orqueio.example.postalhub.production.domain.ProcessedMessage;
import io.orqueio.example.postalhub.production.model.ProductionPayload;
import io.orqueio.example.postalhub.production.model.WorkerMessage;
import io.orqueio.example.postalhub.production.model.WorkerResponse;
import io.orqueio.example.postalhub.production.repository.ProcessedMessageRepository;
import io.orqueio.example.postalhub.production.service.ProductionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Kafka consumer for production service commands.
 * Listens to postalhub.production.command and responds to postalhub.production.reply.
 * Idempotency check: prevents duplicate processing via database.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductionConsumer {

    private static final String COMMAND_TOPIC = "postalhub.production.command";
    private static final String REPLY_TOPIC = "postalhub.production.reply";

    private final ProductionService productionService;
    private final KafkaTemplate<String, WorkerResponse> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final ProcessedMessageRepository processedMessageRepository;

    @KafkaListener(topics = COMMAND_TOPIC, groupId = "production-service")
    public void onCommand(WorkerMessage command, Acknowledgment acknowledgment) {
        ProductionPayload payload = null;
        try {
            String messageId = command.getMessageId();

            // Check idempotency: has this message been processed?
            var cached = processedMessageRepository.findByMessageId(messageId);
            if (cached.isPresent()) {
                log.info("[PRODUCTION] Duplicate message detected (messageId: {}), resending cached response", messageId);
                ProcessedMessage pm = cached.get();
                payload = objectMapper.readValue(command.getPayload(), ProductionPayload.class);
                sendResponse(command.getCorrelationId(), pm.getShipmentId(), pm.getSuccess(), pm.getResult());
                acknowledgment.acknowledge();
                return;
            }

            payload = objectMapper.readValue(command.getPayload(), ProductionPayload.class);

            if ("EXECUTE".equals(command.getAction())) {
                handleExecute(command.getCorrelationId(), payload, messageId);
            } else if ("COMPENSATE".equals(command.getAction())) {
                handleCompensate(command.getCorrelationId(), payload, messageId);
            } else {
                log.warn("[PRODUCTION] Unknown action: {}", command.getAction());
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("[PRODUCTION] Error processing command", e);
            String shipmentId = (payload != null) ? payload.getShipmentId() : "UNKNOWN";
            sendResponse(command.getCorrelationId(), shipmentId, false, "Processing error: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    private void handleExecute(String correlationId, ProductionPayload payload, String messageId) {
        String shipmentId = payload.getShipmentId();
        log.info("[PRODUCTION] EXECUTE command received for shipment {}", shipmentId);

        // Execution mode: simulate production failure for testing
        if ("PRODUCTION_FAILED".equals(payload.getExecutionMode())) {
            String errorMsg = String.format(
                "DEMO: Production service failure for document '%s' (simulated PDF validation error)",
                payload.getDocumentPath()
            );
            log.warn("[PRODUCTION] Execution mode PRODUCTION_FAILED: {}", errorMsg);
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", false, errorMsg);
            sendResponse(correlationId, shipmentId, false, errorMsg);
            return;
        }

        try {
            String printApprovalId = productionService.validateAndGeneratePrintApproval(
                    shipmentId,
                    payload.getDocumentPath()
            );

            String message = String.format("PDF validated successfully. Print Approval generated: %s", printApprovalId);
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", true, message);
            sendResponse(correlationId, shipmentId, true, message);

        } catch (ProductionService.DocumentValidationException e) {
            log.error("[PRODUCTION] Document validation failed for shipment {}: {}", shipmentId, e.getMessage());
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", false, e.getMessage());
            sendResponse(correlationId, shipmentId, false, e.getMessage());
        }
    }

    private void handleCompensate(String correlationId, ProductionPayload payload, String messageId) {
        String shipmentId = payload.getShipmentId();
        log.info("[PRODUCTION] COMPENSATE command received for shipment {}", shipmentId);

        try {
            productionService.cancelProduction(shipmentId);
            String message = "Production cancelled successfully";
            log.info("[PRODUCTION-COMPENSATE] {}", message);
            recordProcessedMessage(messageId, shipmentId, "COMPENSATE", true, message);
            sendResponse(correlationId, shipmentId, true, message);
        } catch (Exception e) {
            log.error("[PRODUCTION-COMPENSATE] Error cancelling production: {}", e.getMessage());
            String errorMsg = "Production cancellation failed: " + e.getMessage();
            recordProcessedMessage(messageId, shipmentId, "COMPENSATE", false, errorMsg);
            sendResponse(correlationId, shipmentId, false, errorMsg);
        }
    }

    private void recordProcessedMessage(String messageId, String shipmentId, String action, boolean success, String result) {
        ProcessedMessage pm = ProcessedMessage.builder()
                .messageId(messageId)
                .shipmentId(shipmentId)
                .action(action)
                .success(success)
                .result(result)
                .processedAt(LocalDateTime.now())
                .build();
        processedMessageRepository.save(pm);
    }

    private void sendResponse(String correlationId, String shipmentId, boolean success, String message) {
        WorkerResponse response = new WorkerResponse(correlationId, success, message);
        kafkaTemplate.send(REPLY_TOPIC, shipmentId, response);
        log.info("[PRODUCTION] Sent response: {} - {}", success ? "SUCCESS" : "FAILURE", message);
    }
}
