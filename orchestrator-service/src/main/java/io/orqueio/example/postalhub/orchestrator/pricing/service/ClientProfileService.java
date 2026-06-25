package io.orqueio.example.postalhub.orchestrator.pricing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;


@Service
public class ClientProfileService {

    private static final Logger log = LoggerFactory.getLogger(ClientProfileService.class);

    /** Explicit default for clients whose segment is not yet in the profile store. */
    static final String DEFAULT_SEGMENT = "PME";

    public String resolveSegment(String clientId) {
        if (clientId == null || clientId.isBlank()) {
            log.warn("[CLIENT] clientId absent — impossible de résoudre le segment, défaut '{}'."
                    + " Ajouter clientSegment explicitement dans la requête pour éviter ce fallback.",
                    DEFAULT_SEGMENT);
            return DEFAULT_SEGMENT;
        }
        log.warn("[CLIENT] ClientProfileService non connectée (clientId='{}') — défaut '{}'."
                + " Implémenter la résolution depuis le référentiel client.",
                clientId, DEFAULT_SEGMENT);
        return DEFAULT_SEGMENT;
    }
}
