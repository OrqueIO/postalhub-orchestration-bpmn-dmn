package io.orqueio.example.postalhub.shipping.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.orqueio.example.postalhub.shipping.domain.ProcessedMessage;
import io.orqueio.example.postalhub.shipping.model.ShippingPayload;
import io.orqueio.example.postalhub.shipping.model.WorkerMessage;
import io.orqueio.example.postalhub.shipping.model.WorkerResponse;
import io.orqueio.example.postalhub.shipping.repository.ProcessedMessageRepository;
import io.orqueio.example.postalhub.shipping.service.ShippingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Kafka consumer for shipping service commands.
 * Listens to postalhub.shipping.command and responds to postalhub.shipping.reply.
 * Idempotency check: prevents duplicate processing via database.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShippingConsumer {

    private static final String COMMAND_TOPIC = "postalhub.shipping.command";
    private static final String REPLY_TOPIC = "postalhub.shipping.reply";

    private final ShippingService shippingService;
    private final KafkaTemplate<String, WorkerResponse> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final ProcessedMessageRepository processedMessageRepository;

    @KafkaListener(topics = COMMAND_TOPIC, groupId = "shipping-service")
    public void onCommand(WorkerMessage command, Acknowledgment acknowledgment) {
        ShippingPayload payload = null;
        String shipmentId = null;
        try {
            String messageId = command.getMessageId();

            // Check idempotency: has this message been processed?
            var cached = processedMessageRepository.findByMessageId(messageId);
            if (cached.isPresent()) {
                log.info("[SHIPPING] Duplicate message detected (messageId: {}), resending cached response", messageId);
                ProcessedMessage pm = cached.get();
                sendResponse(command.getCorrelationId(), pm.getShipmentId(), pm.getSuccess(), pm.getResult());
                acknowledgment.acknowledge();
                return;
            }

            payload = objectMapper.readValue(command.getPayload(), ShippingPayload.class);
            shipmentId = payload.getShipmentId();

            if ("EXECUTE".equals(command.getAction())) {
                handleExecute(command.getCorrelationId(), payload, messageId);
            } else if ("COMPENSATE".equals(command.getAction())) {
                handleCompensate(command.getCorrelationId(), payload, messageId);
            } else {
                log.warn("[SHIPPING] Unknown action: {}", command.getAction());
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("[SHIPPING] Error processing command", e);
            sendResponse(command.getCorrelationId(), shipmentId, false, "Processing error: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    private void handleExecute(String correlationId, ShippingPayload payload, String messageId) {
        String shipmentId = payload.getShipmentId();
        log.info("[SHIPPING] EXECUTE command received for shipment {}", shipmentId);

        // Execution mode: simulate shipping failure for testing
        if ("SHIPPING_FAILED".equals(payload.getExecutionMode())) {
            String errorMsg = String.format(
                "DEMO: Shipping service failure for mode '%s' to '%s' (simulated carrier API timeout)",
                payload.getShippingMode() != null ? payload.getShippingMode() : "Unknown",
                payload.getDestination() != null ? payload.getDestination() : "Unknown"
            );
            log.warn("[SHIPPING] Execution mode SHIPPING_FAILED: {}", errorMsg);
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", false, errorMsg);
            sendResponse(correlationId, shipmentId, false, errorMsg);
            return;
        }

        try {
            String trackingNumber = shippingService.routeAndShip(
                    shipmentId,
                    payload.getShippingMode(),
                    payload.getDestination()
            );

            String message = String.format("Shipped successfully. Tracking: %s", trackingNumber);
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", true, message);
            sendResponse(correlationId, shipmentId, true, message);

        } catch (ShippingService.ShippingException e) {
            log.error("[SHIPPING] Shipping failed for shipment {}: {}", shipmentId, e.getMessage());
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", false, e.getMessage());
            sendResponse(correlationId, shipmentId, false, e.getMessage());
        }
    }

    private void handleCompensate(String correlationId, ShippingPayload payload, String messageId) {
        String shipmentId = payload.getShipmentId();
        log.info("[SHIPPING] COMPENSATE command received for shipment {}", shipmentId);

        try {
            shippingService.cancelShipment(shipmentId);
            String message = "Shipment cancelled successfully";
            recordProcessedMessage(messageId, shipmentId, "COMPENSATE", true, message);
            sendResponse(correlationId, shipmentId, true, message);
        } catch (Exception e) {
            log.error("[SHIPPING-COMPENSATE] Error cancelling shipment: {}", e.getMessage());
            String errorMsg = "Shipment cancellation failed: " + e.getMessage();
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
        kafkaTemplate.send(REPLY_TOPIC, shipmentId != null ? shipmentId : correlationId, response);
        log.info("[SHIPPING] Sent response: {} - {}", success ? "SUCCESS" : "FAILURE", message);
    }
}
