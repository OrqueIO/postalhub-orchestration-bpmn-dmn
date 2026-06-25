package io.orqueio.example.postalhub.orchestrator.kafka;

import io.orqueio.example.postalhub.orchestrator.model.WorkerResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Temporary buffer for worker responses that arrive before the process is ready.
 * Uses TTL to prevent memory leaks. Stores responses keyed by correlationId.
 */
@Slf4j
@Component
public class ResponseBuffer {

    private static final long TTL_MINUTES = 5;
    private final ConcurrentHashMap<String, CachedResponse> buffer = new ConcurrentHashMap<>();

    /**
     * Store a response for later retrieval if the process wasn't ready.
     */
    public void buffer(WorkerResponse response) {
        long expiryTime = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(TTL_MINUTES);
        buffer.put(response.getCorrelationId(), new CachedResponse(response, expiryTime));
        log.debug("[RESPONSE_BUFFER] Buffered response for process {}", response.getCorrelationId());
    }

    /**
     * Retrieve a buffered response if available and not expired.
     * Removes it from the buffer after retrieval.
     */
    public WorkerResponse retrieve(String correlationId) {
        CachedResponse cached = buffer.remove(correlationId);
        if (cached == null) {
            return null;
        }

        if (System.currentTimeMillis() > cached.expiryTime) {
            log.warn("[RESPONSE_BUFFER] Cached response expired for process {}", correlationId);
            return null;
        }

        log.debug("[RESPONSE_BUFFER] Retrieved buffered response for process {}", correlationId);
        return cached.response;
    }

    /**
     * Cleanup expired entries periodically.
     */
    public void cleanup() {
        long now = System.currentTimeMillis();
        buffer.entrySet().removeIf(entry -> entry.getValue().expiryTime < now);
    }

    private static class CachedResponse {
        final WorkerResponse response;
        final long expiryTime;

        CachedResponse(WorkerResponse response, long expiryTime) {
            this.response = response;
            this.expiryTime = expiryTime;
        }
    }
}
