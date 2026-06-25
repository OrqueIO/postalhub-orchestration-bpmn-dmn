package io.orqueio.example.postalhub.orchestrator.delegate;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.orqueio.bpm.engine.delegate.DelegateExecution;
import io.orqueio.bpm.engine.delegate.JavaDelegate;
import io.orqueio.example.postalhub.orchestrator.model.WorkerMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Generic Kafka message producer delegate used by the callworker subprocess.
 * Sends commands to worker services via Kafka topics.
 */
@Slf4j
@Component("messageProducer")
@RequiredArgsConstructor
public class MessageProducerDelegate implements JavaDelegate {

    private final KafkaTemplate<String, WorkerMessage> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void execute(DelegateExecution execution) throws Exception {
        String commandTopic = (String) execution.getVariable("commandTopic");
        String action = (String) execution.getVariable("workerAction");
        String shipmentId = (String) execution.getVariable("shipmentId");

        if (commandTopic == null) {
            throw new IllegalArgumentException("commandTopic variable is null");
        }
        if (action == null) {
            throw new IllegalArgumentException("workerAction variable is null");
        }

        // Build payload with all business variables
        Map<String, Object> payloadMap = new HashMap<>();
        payloadMap.put("shipmentId", shipmentId);
        payloadMap.put("clientId", execution.getVariable("clientId"));
        payloadMap.put("documentPath", execution.getVariable("documentPath"));
        payloadMap.put("shippingMode", execution.getVariable("shippingMode"));
        payloadMap.put("destination", execution.getVariable("destination"));

        // Add pricing variables (extract from DMN result object)
        addPricingVariables(execution, payloadMap);

        // Add pageCount only for billing worker (for invoice amount calculation)
        if ("postalhub.billing.command".equals(commandTopic)) {
            payloadMap.put("pageCount", execution.getVariable("pageCount"));
        }

        // Add execution mode if present
        Object executionMode = execution.getVariable("executionMode");
        if (executionMode != null) {
            payloadMap.put("executionMode", executionMode);
        }

        String jsonPayload = objectMapper.writeValueAsString(payloadMap);
        String messageId = UUID.randomUUID().toString();

        String correlationId = execution.getProcessInstanceId();
        String parentId = execution.getParentId();
        if (parentId != null) {
            correlationId = parentId;
            log.debug("[SAGA] Using parent process ID for correlation: {}", correlationId);
        }

        WorkerMessage message = new WorkerMessage(
                messageId,
                correlationId,
                action,
                jsonPayload
        );

        log.info("[SAGA] Sending {} to topic '{}' for shipment {} (messageId: {})", action, commandTopic, shipmentId, messageId);
        kafkaTemplate.send(commandTopic, shipmentId, message);
    }

    /**
     * Extracts pricing variables from execution context.
     * Variables are set by RequestPricingDelegate after the DMN evaluation chain :
     *   grossPrice          → baseUnitPrice       (gross price before discount)
     *   printingDiscountRate → appliedDiscountRate (rate 0..1, already 0 when postageDiscountable=false)
     *   netPrice            → discountedUnitPrice  (net price after discount)
     */
    private void addPricingVariables(DelegateExecution execution, Map<String, Object> payloadMap) {
        Double baseUnitPrice       = extractDoubleValue(execution.getVariable("grossPrice"));
        Double appliedDiscountRate = extractDoubleValue(execution.getVariable("printingDiscountRate"));
        Double discountedUnitPrice = extractDoubleValue(execution.getVariable("netPrice"));

        payloadMap.put("baseUnitPrice",       baseUnitPrice);
        payloadMap.put("appliedDiscountRate",  appliedDiscountRate);
        payloadMap.put("discountedUnitPrice",  discountedUnitPrice);

        log.info("[SAGA] Pricing: baseUnitPrice={}, appliedDiscountRate={}, discountedUnitPrice={}",
                baseUnitPrice, appliedDiscountRate, discountedUnitPrice);
    }

    private Double extractDoubleValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Double) {
            return (Double) value;
        }
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException e) {
                log.warn("[SAGA] Could not parse as Double: {}", value);
                return null;
            }
        }
        return null;
    }

}

