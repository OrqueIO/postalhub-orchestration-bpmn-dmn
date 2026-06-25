package io.orqueio.example.postalhub.shipping.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Business logic for mail shipping: routing based on shipping mode and destination.
 */
@Slf4j
@Service
public class ShippingService {

    private final Map<String, String> activeShipments = new ConcurrentHashMap<>();

    /**
     * Routes and ships mail based on mode and destination.
     *
     * @param shipmentId   Unique identifier for the shipment
     * @param shippingMode Shipping mode (LRE, RECOMMANDE, STANDARD)
     * @param destination  Destination address
     * @return Tracking number for the shipment
     * @throws ShippingException if shipping fails
     */
    public String routeAndShip(String shipmentId, String shippingMode, String destination) {
        log.info("[SHIPPING] Processing shipment {} - Mode: {}, Destination: {}",
                shipmentId, shippingMode, destination);

        // Validate inputs
        if (shippingMode == null || destination == null) {
            throw new ShippingException("Shipping mode or destination is null");
        }

        // Route based on mode
        String trackingNumber;
        switch (shippingMode.toUpperCase()) {
            case "LRE":
                trackingNumber = shipLRE(shipmentId, destination);
                break;
            case "RECOMMANDE":
            case "RECOMMANDÉ AR":
                trackingNumber = shipRegistered(shipmentId, destination);
                break;
            case "STANDARD":
            case "STANDARD J+3":
                trackingNumber = shipStandard(shipmentId, destination);
                break;
            case "PRIORITAIRE":
            case "PRIORITAIRE J+1":
                trackingNumber = shipPriority(shipmentId, destination);
                break;
            default:
                throw new ShippingException("Unknown shipping mode: " + shippingMode);
        }

        activeShipments.put(shipmentId, trackingNumber);
        log.info("[SHIPPING] Shipped successfully - Tracking: {}", trackingNumber);
        return trackingNumber;
    }

    /**
     * Ships via LRE (Lettre Recommandée Électronique - Electronic Registered Mail).
     */
    private String shipLRE(String shipmentId, String destination) {
        log.info("[SHIPPING-LRE] Sending to {} via AR24 API", destination);

        // Simulate rare API failure
        if (destination.contains("unreachable")) {
            throw new ShippingException("AR24 API unreachable - LRE shipping failed");
        }

        return "LRE-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
    }

    /**
     * Ships via postal registered mail (recommandé).
     */
    private String shipRegistered(String shipmentId, String destination) {
        log.info("[SHIPPING-REGISTERED] Sending to {} via La Poste with tracking", destination);
        return "REG-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
    }

    /**
     * Ships via standard postal mail.
     */
    private String shipStandard(String shipmentId, String destination) {
        log.info("[SHIPPING-STANDARD] Sending to {} via standard mail", destination);
        return "STD-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
    }

    /**
     * Ships via priority postal mail.
     */
    private String shipPriority(String shipmentId, String destination) {
        log.info("[SHIPPING-PRIORITY] Sending to {} via priority mail (J+1)", destination);
        return "PRI-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
    }

    /**
     * Cancels a shipment.
     *
     * @param shipmentId The shipment identifier
     */
    public void cancelShipment(String shipmentId) {
        String trackingNumber = activeShipments.remove(shipmentId);
        if (trackingNumber != null) {
            log.info("[SHIPPING-COMPENSATE] Cancelled shipment {} with tracking {}",
                    shipmentId, trackingNumber);
        } else {
            log.warn("[SHIPPING-COMPENSATE] No active shipment found for shipment {}", shipmentId);
        }
    }

    /**
     * Exception thrown when shipping fails.
     */
    public static class ShippingException extends RuntimeException {
        public ShippingException(String message) {
            super(message);
        }
    }
}
