package io.orqueio.example.postalhub.billing.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.orqueio.example.postalhub.billing.domain.Invoice;
import io.orqueio.example.postalhub.billing.domain.ProcessedMessage;
import io.orqueio.example.postalhub.billing.model.BillingPayload;
import io.orqueio.example.postalhub.billing.model.WorkerMessage;
import io.orqueio.example.postalhub.billing.model.WorkerResponse;
import io.orqueio.example.postalhub.billing.repository.ProcessedMessageRepository;
import io.orqueio.example.postalhub.billing.service.BillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Kafka consumer for billing service commands.
 * Listens to postalhub.billing.command and responds to postalhub.billing.reply.
 * Idempotency check: prevents duplicate processing via database.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BillingConsumer {

    private static final String COMMAND_TOPIC = "postalhub.billing.command";
    private static final String REPLY_TOPIC = "postalhub.billing.reply";

    private final BillingService billingService;
    private final KafkaTemplate<String, WorkerResponse> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final ProcessedMessageRepository processedMessageRepository;

    @KafkaListener(topics = COMMAND_TOPIC, groupId = "billing-service")
    public void onCommand(WorkerMessage command, Acknowledgment acknowledgment) {
        BillingPayload payload = null;
        try {
            String messageId = command.getMessageId();

            var cached = processedMessageRepository.findByMessageId(messageId);
            if (cached.isPresent()) {
                log.info("[BILLING] Duplicate message detected (messageId: {}), resending cached response", messageId);
                ProcessedMessage pm = cached.get();
                payload = objectMapper.readValue(command.getPayload(), BillingPayload.class);
                sendResponse(command.getCorrelationId(), pm.getShipmentId(), pm.getSuccess(), pm.getResult());
                acknowledgment.acknowledge();
                return;
            }

            payload = objectMapper.readValue(command.getPayload(), BillingPayload.class);

            if ("EXECUTE".equals(command.getAction())) {
                handleExecute(command.getCorrelationId(), payload, messageId);
            } else if ("COMPENSATE".equals(command.getAction())) {
                handleCompensate(command.getCorrelationId(), payload, messageId);
            } else {
                log.warn("[BILLING] Unknown action: {}", command.getAction());
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("[BILLING] Error processing command", e);
            String shipmentId = (payload != null) ? payload.getShipmentId() : "UNKNOWN";
            sendResponse(command.getCorrelationId(), shipmentId, false, "Processing error: " + e.getMessage());
            acknowledgment.acknowledge();
        }
    }

    private void handleExecute(String correlationId, BillingPayload payload, String messageId) {
        String shipmentId = payload.getShipmentId();
        log.info("[BILLING] EXECUTE command received for shipment {}", shipmentId);

        // Execution mode: simulate billing failure for testing
        if ("BILLING_FAILED".equals(payload.getExecutionMode())) {
            String errorMsg = String.format(
                "DEMO: Billing service failure for client '%s' (simulated database connection timeout)",
                payload.getClientId()
            );
            log.warn("[BILLING] Execution mode BILLING_FAILED: {}", errorMsg);
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", false, errorMsg);
            sendResponse(correlationId, shipmentId, false, errorMsg);
            return;
        }

        try {
            Double unitPrice = payload.getDiscountedUnitPrice();
            Integer pageCount = payload.getPageCount();
            BigDecimal amount = new BigDecimal(unitPrice * pageCount);

            String reference = String.format("INV-%s", shipmentId);

            Invoice invoice = billingService.createInvoice(reference, payload.getClientId(), amount, shipmentId);

            String message = String.format("Invoice created successfully. Reference: %s (ID: %d)",
                    reference, invoice.getId());

            log.info("[BILLING] {}", message);
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", true, message);
            sendResponse(correlationId, shipmentId, true, message);

        } catch (BillingService.InvoiceAlreadyExistsException e) {
            log.error("[BILLING] Invoice already exists for shipment {}: {}", shipmentId, e.getMessage());
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", false, e.getMessage());
            sendResponse(correlationId, shipmentId, false, e.getMessage());
        } catch (Exception e) {
            log.error("[BILLING] Error creating invoice for shipment {}: {}", shipmentId, e.getMessage());
            String errorMsg = "Invoice creation failed: " + e.getMessage();
            recordProcessedMessage(messageId, shipmentId, "EXECUTE", false, errorMsg);
            sendResponse(correlationId, shipmentId, false, errorMsg);
        }
    }

    private void handleCompensate(String correlationId, BillingPayload payload, String messageId) {
        String shipmentId = payload.getShipmentId();
        log.info("[BILLING] COMPENSATE command received for shipment {}", shipmentId);

        try {
            billingService.cancelInvoiceByShipment(shipmentId);
            String message = "Invoice cancelled successfully";
            log.info("[BILLING-COMPENSATE] {}", message);
            recordProcessedMessage(messageId, shipmentId, "COMPENSATE", true, message);
            sendResponse(correlationId, shipmentId, true, message);
        } catch (Exception e) {
            log.error("[BILLING-COMPENSATE] Error cancelling invoice: {}", e.getMessage());
            String errorMsg = "Invoice cancellation failed: " + e.getMessage();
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
        log.info("[BILLING] Sent response: {} - {}", success ? "SUCCESS" : "FAILURE", message);
    }
}
