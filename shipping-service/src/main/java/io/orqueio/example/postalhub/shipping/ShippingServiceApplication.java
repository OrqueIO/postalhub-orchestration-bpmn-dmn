package io.orqueio.example.postalhub.shipping;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Shipping Service - Responsible for routing and dispatching mail shipments.
 * Consumes commands from postalhub.shipping.command topic.
 */
@SpringBootApplication
public class ShippingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShippingServiceApplication.class, args);
    }
}
