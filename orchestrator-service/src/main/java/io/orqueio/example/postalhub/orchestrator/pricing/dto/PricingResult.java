package io.orqueio.example.postalhub.orchestrator.pricing.dto;

import java.math.BigDecimal;

/**
 * Pricing result.
 * printingCost, postageCost, grossPrice, netPrice → euros excluding tax
 * printingDiscountPct, postageDiscountPct → % applied (volume × segment)
 * shippingMode → calculated shipping mode (e.g. "Standard J+3", "LRE", "NO_ELIGIBLE_MODE")
 */
public record PricingResult(
        BigDecimal printingCost,
        BigDecimal postageCost,
        BigDecimal grossPrice,
        BigDecimal printingDiscountPct,
        BigDecimal postageDiscountPct,
        BigDecimal netPrice,
        String     currency,
        String     shippingMode
) {}
