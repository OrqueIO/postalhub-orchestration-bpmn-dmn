package io.orqueio.example.postalhub.orchestrator.delegate;

import io.orqueio.bpm.engine.delegate.DelegateExecution;
import io.orqueio.bpm.engine.delegate.JavaDelegate;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ErrorMessageTemplates;
import io.orqueio.example.postalhub.orchestrator.exception.formatting.ExceptionFormatter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * FetchDocumentDelegate — valide les variables du processus et prépare le contexte
 * avant Task_CalculatePricing.
 *
 * Toutes les variables de tarification (serviceType, destination, paperFormat, etc.)
 * sont injectées en amont par PostalSendingController. Ce délégué ne calcule pas de prix :
 * la tarification est entièrement prise en charge par Task_CalculatePricing
 * via pricingServiceDelegate → PricingService.
 *
 * INCIDENT_DEMO : lance une RuntimeException pour simuler un incident sur cette tâche.
 */
@Slf4j
@Component("fetchDocumentDelegate")
public class FetchDocumentDelegate implements JavaDelegate {

    @Override
    public void execute(DelegateExecution execution) throws Exception {
        String shipmentId    = (String) execution.getVariable("shipmentId");
        String clientId      = (String) execution.getVariable("clientId");
        String documentPath  = (String) execution.getVariable("documentPath");
        String executionMode = (String) execution.getVariable("executionMode");
        if (executionMode == null) executionMode = "SUCCESSFUL";

        log.info("[FETCH-DOCUMENT] Processing shipment: {} (client: {}, mode: {})",
                shipmentId, clientId, executionMode);

        if ("INCIDENT_DEMO".equals(executionMode)) {

            log.error("[FETCH-DOCUMENT] INCIDENT_DEMO mode — simulating task failure for shipment={}, client={}",
                    shipmentId, clientId);


            String errorMessage = ExceptionFormatter.formatWithTemplate(execution,
                    ErrorMessageTemplates.DEMO_FETCH_DOCUMENT_FAILURE,
                    "documentPath", documentPath);


            execution.setVariable("incidentShipmentId", shipmentId);
            execution.setVariable("incidentClientId", clientId);

            throw new RuntimeException(errorMessage);
        }

        log.info("[FETCH-DOCUMENT] Document variables ready for pricing computation (shipment={}, client={})",
                shipmentId, clientId);
    }
}
