package io.orqueio.example.postalhub.orchestrator.delegate;

import io.orqueio.bpm.engine.delegate.BpmnError;
import io.orqueio.bpm.engine.delegate.DelegateExecution;
import io.orqueio.bpm.engine.delegate.JavaDelegate;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ErrorMessageTemplates;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ExceptionFormatter;
import io.orqueio.example.postalhub.orchestrator.pricing.dto.PostalMailRequest;
import io.orqueio.example.postalhub.orchestrator.pricing.dto.PricingResult;
import io.orqueio.example.postalhub.orchestrator.pricing.exception.BusinessException;
import io.orqueio.example.postalhub.orchestrator.pricing.service.PricingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;


@Slf4j
@Component("pricingServiceDelegate")
@RequiredArgsConstructor
public class PricingServiceDelegate implements JavaDelegate {

    private final PricingService pricingService;

    @Override
    public void execute(DelegateExecution execution) {
        String shipmentId = (String) execution.getVariable("shipmentId");
        String clientId = (String) execution.getVariable("clientId");

        log.info("[PRICING] Calcul du prix pour shipment={}, client={}, processInstance={}",
                shipmentId, clientId, execution.getProcessInstanceId());

        // ── 1. Map BPMN variables → PostalMailRequest ─────────────────────────

        String clientSegment = getStrOrNull(execution, "clientSegment");
        if (clientSegment == null) {

            String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                    ErrorMessageTemplates.PRICING_CLIENT_SEGMENT_MISSING,
                    "processInstanceId", execution.getProcessInstanceId());
            throw new BpmnError("PRICING_SYSTEM_ERROR", errorMessage);
        }

        PostalMailRequest request = new PostalMailRequest(
                requireInt(execution,  "pageCount"),
                requireBool(execution, "duplexPrinting"),
                requireStr(execution,  "color"),
                requireStr(execution,  "paperFormat"), // e.g. "A4(80g)"
                requireStr(execution,  "serviceType"),
                requireStr(execution,  "destination"),
                requireInt(execution,  "clientMonthlyVolume"),
                clientSegment,
                getStrOrNull(execution, "submissionChannel")
        );

        log.debug("[PRICING] Requête : {}", request);

        // ── 2. Direct service call (local DMN, no HTTP) ───────────────────────
        PricingResult result;
        try {
            result = pricingService.computePrice(request);
        } catch (BusinessException e) {

            log.warn("[PRICING] Règle métier non satisfaite pour shipment={}: {}", shipmentId, e);

            String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                    ErrorMessageTemplates.PRICING_BUSINESS_RULE_VIOLATION,
                    "errorCode", e.getErrorCode(),
                    "errorMessage", e.getMessage());
            throw new BpmnError("PRICING_ELIGIBILITY_ERROR", errorMessage);
        } catch (Exception e) {

            log.error("[PRICING] Erreur technique inattendue pour shipment={}: {}", shipmentId, e.getMessage(), e);

            String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                    ErrorMessageTemplates.PRICING_TECHNICAL_ERROR,
                    "errorDetails", e.getMessage());
            throw new BpmnError("PRICING_SYSTEM_ERROR", errorMessage);
        }

        log.info("[PRICING] netPrice={} EUR (grossPrice={}), shippingMode={}",
                result.netPrice(), result.grossPrice(), result.shippingMode());

        // ── 3. Store results in the process ───────────────────────────────────

        execution.setVariable("printingCost",        result.printingCost().doubleValue());
        execution.setVariable("postageCost",          result.postageCost().doubleValue());
        execution.setVariable("grossPrice",           result.grossPrice().doubleValue());
        execution.setVariable("netPrice",             result.netPrice().doubleValue());
        execution.setVariable("printingDiscountPct",  result.printingDiscountPct().doubleValue());
        execution.setVariable("postageDiscountPct",   result.postageDiscountPct().doubleValue());
        execution.setVariable("currency",             result.currency());
        execution.setVariable("shippingMode",         result.shippingMode());
    }

    // ── Mandatory variable helpers ────────────────────────────────────────────

    private int requireInt(DelegateExecution exec, String key) {
        Object v = exec.getVariable(key);
        if (v == null) {

            String errorMessage = ExceptionFormatter.formatWithTemplate(exec,
                    ErrorMessageTemplates.PRICING_VARIABLE_MISSING,
                    "variableName", key);
            throw new BpmnError("PRICING_SYSTEM_ERROR", errorMessage);
        }
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s) {
            try { return Integer.parseInt(s); }
            catch (NumberFormatException e) {

                String errorMessage = ExceptionFormatter.formatWithTemplate(exec,
                        ErrorMessageTemplates.PRICING_VARIABLE_INVALID_INTEGER,
                        "variableName", key,
                        "value", s);
                throw new BpmnError("PRICING_SYSTEM_ERROR", errorMessage);
            }
        }

        String errorMessage = ExceptionFormatter.formatWithTemplate(exec,
                ErrorMessageTemplates.PRICING_VARIABLE_UNEXPECTED_TYPE,
                "variableName", key,
                "actualType", v.getClass().getSimpleName());
        throw new BpmnError("PRICING_SYSTEM_ERROR", errorMessage);
    }

    private boolean requireBool(DelegateExecution exec, String key) {
        Object v = exec.getVariable(key);
        if (v == null) {

            String errorMessage = ExceptionFormatter.formatWithTemplate(exec,
                    ErrorMessageTemplates.PRICING_VARIABLE_MISSING,
                    "variableName", key);
            throw new BpmnError("PRICING_SYSTEM_ERROR", errorMessage);
        }
        if (v instanceof Boolean b) return b;
        if (v instanceof String s)  return Boolean.parseBoolean(s);

        String errorMessage = ExceptionFormatter.formatWithTemplate(exec,
                ErrorMessageTemplates.PRICING_VARIABLE_UNEXPECTED_TYPE,
                "variableName", key,
                "actualType", v.getClass().getSimpleName());
        throw new BpmnError("PRICING_SYSTEM_ERROR", errorMessage);
    }

    private String requireStr(DelegateExecution exec, String key) {
        Object v = exec.getVariable(key);
        if (v == null) {

            String errorMessage = ExceptionFormatter.formatWithTemplate(exec,
                    ErrorMessageTemplates.PRICING_VARIABLE_MISSING,
                    "variableName", key);
            throw new BpmnError("PRICING_SYSTEM_ERROR", errorMessage);
        }
        return v.toString();
    }

    // ── Optional variable helper ──────────────────────────────────────────────

    private String getStrOrNull(DelegateExecution exec, String key) {
        Object v = exec.getVariable(key);
        return v != null ? v.toString() : null;
    }
}
