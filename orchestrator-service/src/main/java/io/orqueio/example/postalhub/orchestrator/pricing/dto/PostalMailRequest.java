package io.orqueio.example.postalhub.orchestrator.pricing.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record PostalMailRequest(

        // Physical document fields — required for all services except "Electronique"
        @Min(1) Integer pageCount,

        Boolean duplexPrinting,

        @Pattern(regexp = "N&B|Couleur") String color,

        @Pattern(regexp = "(A4|A3)\\((80|90|120)g\\)") String paperFormat,

        // Service preference — the DMN ShippingModeSelector derives the actual shippingMode
        @NotNull @Pattern(regexp = "Rapide|Standard|Economique|Certifié|Suivi|Electronique") String serviceType,

        @NotNull @Pattern(regexp = "France|Europe|International") String destination,

        @NotNull @Min(1) int clientMonthlyVolume,

        // Optional Phase 2 fields — null = no segment discount
        @Pattern(regexp = "Particulier|PME|GrandCompte|Administration") String clientSegment,

        @Pattern(regexp = "API|Portail|Batch") String submissionChannel

) {
    /**
     * Physical fields are required for every service except "Electronique" (LRE).
     * LRE is fully dematerialised — no document is printed or posted physically.
     */
    @AssertTrue(message =
            "pageCount, duplexPrinting, color, paperFormat (ex: A4(80g)) sont obligatoires "
            + "pour les services physiques (non-Electronique)")
    public boolean isPhysicalFieldsPresent() {
        if ("Electronique".equals(serviceType)) return true;
        return pageCount != null && duplexPrinting != null
                && color != null && paperFormat != null;
    }

    /**
     * Convenience factory for physical mail requests.
     * @param paperFormat merged format+weight, e.g. {@code "A4(80g)"}, {@code "A3(120g)"}
     */
    public static PostalMailRequest of(int pageCount, Boolean duplexPrinting,
            String color, String paperFormat, String serviceType,
            String destination, int clientMonthlyVolume) {
        return new PostalMailRequest(pageCount, duplexPrinting, color,
                paperFormat, serviceType, destination, clientMonthlyVolume, null, null);
    }

    /** Convenience factory for electronic mail (LRE) — no physical fields required. */
    public static PostalMailRequest ofElectronic(String serviceType,
            String destination, int clientMonthlyVolume) {
        return new PostalMailRequest(null, null, null, null,
                serviceType, destination, clientMonthlyVolume, null, null);
    }
}
