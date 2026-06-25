package io.orqueio.example.postalhub.shipping.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload for shipping service commands.
 * Contains all necessary information for processing mail shipment routing.
 */
@Data
@NoArgsConstructor
public class ShippingPayload {

    @JsonProperty("shipmentId")
    private String shipmentId;

    @JsonProperty("clientId")
    private String clientId;

    @JsonProperty("documentPath")
    private String documentPath;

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
