package io.orqueio.example.postalhub.orchestrator.delegate;

import io.orqueio.bpm.engine.delegate.BpmnError;
import io.orqueio.bpm.engine.delegate.DelegateExecution;
import io.orqueio.bpm.engine.delegate.JavaDelegate;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ErrorMessageTemplates;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ExceptionFormatter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Delegate for simulating incidents during demo scenarios.
 *
 * Used to test error handling and incident tracking without requiring real service failures.
 * Triggered by the "executionMode" variable set at process start.
 *
 * Execution modes:
 * - "SUCCESSFUL" (default) → Process runs normally
 * - "PRICING_FAILURE" → Throws PRICING_ERROR at pricing step
 * - "PRODUCTION_FAILURE" → Throws CALL_KO at production step
 * - "BILLING_FAILURE" → Throws CALL_KO at billing step
 * - "SHIPPING_FAILURE" → Throws CALL_KO at shipping step
 *
 * Integration:
 * - Place in BPMN right after each major step
 * - Checks current activity to know which error to simulate
 * - Sets error variables for ErrorHandler
 */
@Slf4j
@Component("incidentSimulator")
public class IncidentSimulatorDelegate implements JavaDelegate {

    @Override
    public void execute(DelegateExecution execution) throws Exception {
        String executionMode = (String) execution.getVariable("executionMode");
        String currentActivityName = execution.getCurrentActivityName();
        String shipmentId = (String) execution.getVariable("shipmentId");

        // Default to SUCCESSFUL if not specified
        if (executionMode == null || "SUCCESSFUL".equals(executionMode)) {
            log.debug("[INCIDENT] Execution mode is SUCCESSFUL, no incident simulated");
            return;
        }

        log.info("[INCIDENT] Execution mode: {} at activity: {}", executionMode, currentActivityName);

        // Simulate incidents based on execution mode and current activity
        switch (executionMode) {
            case "PRICING_FAILURE":
                if (isAtPricingStep(currentActivityName)) {
                    simulatePricingFailure(execution, shipmentId);
                }
                break;

            case "PRODUCTION_FAILURE":
                if (isAtProductionStep(currentActivityName)) {
                    simulateProductionFailure(execution, shipmentId);
                }
                break;

            case "BILLING_FAILURE":
                if (isAtBillingStep(currentActivityName)) {
                    simulateBillingFailure(execution, shipmentId);
                }
                break;

            case "SHIPPING_FAILURE":
                if (isAtShippingStep(currentActivityName)) {
                    simulateShippingFailure(execution, shipmentId);
                }
                break;

            default:
                log.warn("[INCIDENT] Unknown execution mode: {}", executionMode);
        }
    }

    /**
     * Simulates a pricing calculation failure.
     */
    private void simulatePricingFailure(DelegateExecution execution, String shipmentId) {
        log.warn("[INCIDENT] Simulating PRICING_ERROR for shipment {}", shipmentId);

        String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                ErrorMessageTemplates.DEMO_PRICING_FAILURE);

        execution.setVariable("_errorCode", "PRICING_ERROR");
        execution.setVariable("_errorMessage", "SIMULATED - " + errorMessage);
        execution.setVariable("incidentSimulated", true);
        execution.setVariable("simulatedErrorCode", "PRICING_ERROR");

        throw new BpmnError("PRICING_ERROR", errorMessage);
    }

    /**
     * Simulates a production service failure.
     */
    private void simulateProductionFailure(DelegateExecution execution, String shipmentId) {
        log.warn("[INCIDENT] Simulating CALL_KO (Production) for shipment {}", shipmentId);

        String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                ErrorMessageTemplates.DEMO_PRODUCTION_FAILURE);

        execution.setVariable("_errorCode", "CALL_KO");
        execution.setVariable("_errorMessage", "SIMULATED - Production: " + errorMessage);
        execution.setVariable("incidentSimulated", true);
        execution.setVariable("simulatedErrorCode", "PRODUCTION_FAILURE");
        execution.setVariable("failedService", "Production");

        throw new BpmnError("CALL_KO", errorMessage);
    }

    /**
     * Simulates a billing service failure.
     */
    private void simulateBillingFailure(DelegateExecution execution, String shipmentId) {
        log.warn("[INCIDENT] Simulating CALL_KO (Billing) for shipment {}", shipmentId);

        String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                ErrorMessageTemplates.DEMO_BILLING_FAILURE);

        execution.setVariable("_errorCode", "CALL_KO");
        execution.setVariable("_errorMessage", "SIMULATED - Billing: " + errorMessage);
        execution.setVariable("incidentSimulated", true);
        execution.setVariable("simulatedErrorCode", "BILLING_FAILURE");
        execution.setVariable("failedService", "Billing");

        throw new BpmnError("CALL_KO", errorMessage);
    }

    /**
     * Simulates a shipping service failure.
     */
    private void simulateShippingFailure(DelegateExecution execution, String shipmentId) {
        log.warn("[INCIDENT] Simulating CALL_KO (Shipping) for shipment {}", shipmentId);

        String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                ErrorMessageTemplates.DEMO_SHIPPING_FAILURE);

        execution.setVariable("_errorCode", "CALL_KO");
        execution.setVariable("_errorMessage", "SIMULATED - Shipping: " + errorMessage);
        execution.setVariable("incidentSimulated", true);
        execution.setVariable("simulatedErrorCode", "SHIPPING_FAILURE");
        execution.setVariable("failedService", "Shipping");

        throw new BpmnError("CALL_KO", errorMessage);
    }

    // ========================================
    // Helper methods to detect current step
    // ========================================

    private boolean isAtPricingStep(String activityName) {
        return activityName != null && (
                activityName.contains("Pricing") ||
                activityName.contains("Calculate") ||
                activityName.equals("Task_CalculatePricing")
        );
    }

    private boolean isAtProductionStep(String activityName) {
        return activityName != null && (
                activityName.contains("Production") ||
                activityName.contains("Produce") ||
                activityName.equals("CallProduction") ||
                activityName.contains("Check-Production")
        );
    }

    private boolean isAtBillingStep(String activityName) {
        return activityName != null && (
                activityName.contains("Billing") ||
                activityName.contains("Invoice") ||
                activityName.equals("CallBilling") ||
                activityName.contains("Check-Billing")
        );
    }

    private boolean isAtShippingStep(String activityName) {
        return activityName != null && (
                activityName.contains("Shipping") ||
                activityName.contains("Ship") ||
                activityName.equals("CallShipping") ||
                activityName.contains("Check-Shipping")
        );
    }
}
