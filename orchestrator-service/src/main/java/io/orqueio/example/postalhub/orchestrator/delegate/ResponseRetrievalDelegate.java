package io.orqueio.example.postalhub.orchestrator.delegate;

import io.orqueio.bpm.engine.delegate.DelegateExecution;
import io.orqueio.bpm.engine.delegate.JavaDelegate;
import io.orqueio.example.postalhub.orchestrator.kafka.ResponseBuffer;
import io.orqueio.example.postalhub.orchestrator.model.WorkerResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Retrieves buffered worker responses that arrived before the process was ready.
 * If response is found, sets variables and skips message correlation wait.
 * Used in the callworker subprocess to handle race conditions elegantly.
 */
@Slf4j
@Component("responseRetrieval")
@RequiredArgsConstructor
public class ResponseRetrievalDelegate implements JavaDelegate {

    private final ResponseBuffer responseBuffer;

    @Override
    public void execute(DelegateExecution execution) throws Exception {
        String processInstanceId = execution.getProcessInstanceId();

        // Single attempt - the BPMN loop will retry every 500ms if needed
        WorkerResponse buffered = responseBuffer.retrieve(processInstanceId);

        if (buffered != null) {
            // Response was found in buffer
            log.info("[RESPONSE_RETRIEVAL] Retrieved buffered response for process {} - Success: {}",
                    processInstanceId, buffered.isSuccess());
            execution.setVariable("workerResponse", buffered.getMessage());
            execution.setVariable("workerSuccess", buffered.isSuccess());
            execution.setVariable("responseRetrievedFromBuffer", true);
        } else {
            // No buffered response found, BPMN loop will retry after 500ms
            log.debug("[RESPONSE_RETRIEVAL] No buffered response for process {}, will retry",
                    processInstanceId);
            execution.setVariable("responseRetrievedFromBuffer", false);
        }
    }
}
