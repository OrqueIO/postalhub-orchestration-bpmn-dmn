package io.orqueio.example.postalhub.orchestrator.delegate;

import io.orqueio.bpm.engine.delegate.DelegateExecution;
import io.orqueio.bpm.engine.delegate.JavaDelegate;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ErrorMessageTemplates;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ExceptionFormatter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * FailingDelegate - Simulates a delegate that always fails.
 *
 * Used for demo purposes to show how OrqueIO handles incidents.
 * Throws a RuntimeException to simulate an unrecoverable error.
 */
@Slf4j
@Component("failingDelegate")
public class FailingDelegate implements JavaDelegate {

    @Override
    public void execute(DelegateExecution execution) throws Exception {
        String shipmentId = (String) execution.getVariable("shipmentId");
        String clientId = (String) execution.getVariable("clientId");

        log.error("[FAILING-DELEGATE] Simulating failure for shipment: {}, client: {}", shipmentId, clientId);

        String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                ErrorMessageTemplates.DEMO_DELEGATE_FAILURE);

        throw new RuntimeException(errorMessage);
    }
}
