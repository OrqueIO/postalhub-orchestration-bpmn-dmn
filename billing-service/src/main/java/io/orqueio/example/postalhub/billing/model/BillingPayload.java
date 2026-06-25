package io.orqueio.example.postalhub.billing.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload for billing service commands.
 * Contains all data necessary to create an invoice.
 */
@Data
@NoArgsConstructor
public class BillingPayload {

    @JsonProperty("shipmentId")
    private String shipmentId;

    @JsonProperty("clientId")
    private String clientId;

    @JsonProperty("documentPath")
    private String documentPath;

    @JsonProperty("pageCount")
    private Integer pageCount;

    @JsonProperty("shippingMode")
    private String shippingMode;

    @JsonProperty("destination")
    private String destination;

    @JsonProperty("baseUnitPrice")
    private Double baseUnitPrice;

    @JsonProperty("appliedDiscountRate")
    private Double appliedDiscountRate;

    @JsonProperty("discountedUnitPrice")
    private Double discountedUnitPrice;

    @JsonProperty("executionMode")
    private String executionMode;
}
