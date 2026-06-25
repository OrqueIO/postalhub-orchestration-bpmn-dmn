package io.orqueio.example.postalhub.orchestrator.rest;

import io.orqueio.example.postalhub.orchestrator.pricing.dto.PostalMailRequest;
import io.orqueio.example.postalhub.orchestrator.pricing.dto.PricingResult;
import io.orqueio.example.postalhub.orchestrator.pricing.service.PricingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Direct pricing endpoint — usable independently of the BPMN workflow.
 * The same PricingService is used by the BPMN via PricingServiceDelegate.
 */
@RestController
@RequestMapping("/api")
public class PricingController {

    private final PricingService pricingService;

    public PricingController(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    @PostMapping("/price")
    public ResponseEntity<PricingResult> computePrice(@Valid @RequestBody PostalMailRequest request) {
        return ResponseEntity.ok(pricingService.computePrice(request));
    }
}
