package io.orqueio.example.postalhub.orchestrator.pricing.service;

import io.orqueio.bpm.dmn.engine.DmnDecisionResult;
import io.orqueio.bpm.dmn.engine.DmnDecisionResultEntries;
import io.orqueio.bpm.engine.DecisionService;
import io.orqueio.bpm.engine.ProcessEngine;
import io.orqueio.example.postalhub.orchestrator.pricing.dto.PostalMailRequest;
import io.orqueio.example.postalhub.orchestrator.pricing.dto.PricingResult;
import io.orqueio.example.postalhub.orchestrator.pricing.exception.BusinessException;
import io.orqueio.example.postalhub.orchestrator.pricing.exception.PricingErrorCodes;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@Service
public class PricingService {

    private static final Logger log = LoggerFactory.getLogger(PricingService.class);

    private static final String[] DMN_RESOURCES = {
        "processes/PricingDecisions.dmn"
    };


    private static final Set<String> VALID_SEGMENTS =
            Set.of("Particulier", "PME", "GrandCompte", "Administration");

    private final ProcessEngine processEngine;

    public PricingService(ProcessEngine processEngine) {
        this.processEngine = processEngine;
    }

    @PostConstruct
    public void deploy() {
        var repositoryService = processEngine.getRepositoryService();

        for (String legacyName : new String[]{"pli-postal-pricing", "postal-mail-pricing"}) {
            var legacy = repositoryService.createDeploymentQuery()
                    .deploymentName(legacyName)
                    .list();
            if (!legacy.isEmpty()) {
                legacy.forEach(d -> repositoryService.deleteDeployment(d.getId(), true));
                log.info("[PRICING] Purged {} legacy DMN deployment(s) ({})", legacy.size(), legacyName);
            }
        }

        var deployment = repositoryService
                .createDeployment()
                .name("postal-mail-pricing")
                .enableDuplicateFiltering(true);
        for (String resource : DMN_RESOURCES) {
            deployment.addClasspathResource(resource);
        }
        deployment.deploy();
        log.info("[PRICING] DMN deployment done: {} file(s)", DMN_RESOURCES.length);
    }

    public PricingResult computePrice(PostalMailRequest request) {
        log.debug("[PRICING] computePrice input: {}", request);

        // ── 1. Effective client segment ───────────────────────────────────────
        String clientSegment = request.clientSegment();
        if (clientSegment == null) {
            clientSegment = "PME";
            log.warn("[PRICING] clientSegment not provided — defaulting to 'PME'. " +
                     "Pricing may be incorrect for GrandCompte/Administration clients.");
        }
        if (!VALID_SEGMENTS.contains(clientSegment)) {
            throw new BusinessException(
                    "Unknown client segment: '" + clientSegment + "' — valid values: " + VALID_SEGMENTS,
                    PricingErrorCodes.INVALID_CLIENT_SEGMENT);
        }

        DecisionService ds = processEngine.getDecisionService();

        // ── 2. SMS — ShippingModeSelector évalué une seule fois ──────────────
        Map<String, Object> smsVars = new HashMap<>();
        smsVars.put("serviceType", request.serviceType());
        smsVars.put("destination", request.destination());

        DmnDecisionResult smsResult = ds.evaluateDecisionByKey("ShippingModeSelector")
                .variables(smsVars).evaluate();
        if (smsResult.isEmpty()) {
            throw new BusinessException(
                    "ShippingModeSelector returned no result — verify PricingDecisions.dmn deployment",
                    PricingErrorCodes.INVALID_PRICING_RESULT);
        }
        String shippingMode = smsResult.getSingleResult().<String>getEntry("shippingMode");
        log.debug("[PRICING] shippingMode={} (résolu une fois, injecté dans D9+D8)", shippingMode);

        // ── 3. Appel 0 : ServiceProfile (D9) — classe le service avant tout ──
        Map<String, Object> profileVars = new HashMap<>();
        profileVars.put("serviceType", request.serviceType());
        profileVars.put("destination", request.destination());
        profileVars.put("shippingMode", shippingMode);

        DmnDecisionResult profileResult = ds.evaluateDecisionByKey("ServiceProfile")
                .variables(profileVars).evaluate();
        if (profileResult.isEmpty()) {
            throw new BusinessException(
                    "ServiceProfile returned no result — verify PricingDecisions.dmn deployment",
                    PricingErrorCodes.INVALID_PRICING_RESULT);
        }
        DmnDecisionResultEntries profile = profileResult.getSingleResult();
        boolean requiresPrinting    = Boolean.TRUE.equals(profile.<Boolean>getEntry("requiresPrinting"));
        boolean postageDiscountable = Boolean.TRUE.equals(profile.<Boolean>getEntry("postageDiscountable"));

        // ── 4. Construit les variables DMN — champs physiques uniquement si requis

        Map<String, Object> vars = new HashMap<>();
        vars.put("serviceType",         request.serviceType());
        vars.put("destination",         request.destination());
        vars.put("shippingMode",        shippingMode);
        vars.put("clientSegment",       clientSegment);
        vars.put("clientMonthlyVolume", request.clientMonthlyVolume());
        if (requiresPrinting) {
            vars.put("pageCount",      request.pageCount());
            vars.put("duplexPrinting", request.duplexPrinting());
            vars.put("color",          request.color());
            vars.put("paperFormat",    request.paperFormat()); // e.g. "A4(80g)"
        }

        // ── 5. Appel 1 : PostageTariff (auto-chaîne DWR → D8 ; SMS déjà injecté) ──
        DmnDecisionResult tariffResult = ds.evaluateDecisionByKey("PostageTariff")
                .variables(vars).evaluate();
        if (tariffResult.isEmpty()) {
            throw new BusinessException(
                    "PostageTariff returned no result — verify PricingDecisions.dmn deployment",
                    PricingErrorCodes.INVALID_PRICING_RESULT);
        }
        DmnDecisionResultEntries tariff = tariffResult.getSingleResult();

        // ── 5a. Guard : mode d'expédition non éligible ───────────────────────
        Boolean eligible = tariff.<Boolean>getEntry("eligible");
        if (Boolean.FALSE.equals(eligible)) {
            throw new BusinessException(
                    "Aucun mode d'expédition disponible pour serviceType='" + request.serviceType()
                    + "', destination='" + request.destination() + "'"
                    + " — vérifiez les contraintes de service (ex: Certifié hors France non disponible)",
                    PricingErrorCodes.NO_ELIGIBLE_MODE);
        }
        double postageCostGross = tariff.<Double>getEntry("postageCost")
                                + tariff.<Double>getEntry("weightSurcharge");

        // ── 6. Appel 2 : PrintingCost (D6) — requiresPrinting injecté dans vars ─

        vars.put("requiresPrinting", requiresPrinting);
        DmnDecisionResult printingResult = ds.evaluateDecisionByKey("PrintingCost")
                .variables(vars).evaluate();
        if (printingResult.isEmpty()) {
            throw new BusinessException(
                    "PrintingCost returned no result — verify PricingDecisions.dmn deployment",
                    PricingErrorCodes.INVALID_PRICING_RESULT);
        }
        double printingCostGross = printingResult.getSingleResult().<Double>getEntry("unitPrintingCost");
        if (requiresPrinting && printingCostGross <= 0.0) {
            throw new BusinessException(
                    "PrintingCost returned 0 — D6 base cost rule did not fire "
                    + "(pageCount=" + request.pageCount() + ", color='" + request.color() + "')",
                    PricingErrorCodes.INVALID_PRINTING_COST);
        }

        // ── 7. Appel 3 : VolumeDiscountRate (D7) ─────────────────────────────
        DmnDecisionResult discountResult = ds.evaluateDecisionByKey("VolumeDiscountRate")
                .variables(vars).evaluate();
        if (discountResult.isEmpty()) {
            throw new BusinessException(
                    "VolumeDiscountRate returned no result — verify PricingDecisions.dmn deployment",
                    PricingErrorCodes.INVALID_PRICING_RESULT);
        }
        DmnDecisionResultEntries discount = discountResult.getSingleResult();
        double ri    = discount.<Double>getEntry("printingDiscountRate");
        double rawRa = discount.<Double>getEntry("postageDiscountRate");

        // ── 8. Prix final — arithmétique BigDecimal HALF_UP ──────────────────

        PricingResult result = buildResult(printingCostGross, postageCostGross,
                ri, rawRa, requiresPrinting, postageDiscountable, shippingMode);
        log.debug("[PRICING] computePrice result: {}", result);
        return result;
    }

    private static PricingResult buildResult(double printingCost, double postageCost,
                                             double printingDiscountRate, double postageDiscountRate,
                                             boolean requiresPrinting, boolean postageDiscountable,
                                             String shippingMode) {
        BigDecimal pc    = bd2(printingCost);
        BigDecimal psc   = bd2(postageCost);
        BigDecimal gross = pc.add(psc);

        BigDecimal one = BigDecimal.ONE;
        BigDecimal ri  = BigDecimal.valueOf(printingDiscountRate);
        BigDecimal ra  = BigDecimal.valueOf(postageDiscountRate);

        BigDecimal printingNet = requiresPrinting
                ? pc.multiply(one.subtract(ri))
                : BigDecimal.ZERO;
        BigDecimal postageNet = postageDiscountable
                ? psc.multiply(one.subtract(ra))
                : psc;
        BigDecimal net = printingNet.add(postageNet).setScale(2, RoundingMode.HALF_UP);

        return new PricingResult(pc, psc, gross,
                pct(printingDiscountRate), pct(postageDiscountRate),
                net, "EUR", shippingMode);
    }

    private static BigDecimal bd2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal pct(double rate) {
        return BigDecimal.valueOf(rate * 100).setScale(2, RoundingMode.HALF_UP);
    }
}
