package io.orqueio.example.postalhub.production;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Production Service - Responsible for PDF validation and Print Approval generation.
 * Consumes commands from postalhub.production.command topic.
 */
@SpringBootApplication
public class ProductionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProductionServiceApplication.class, args);
    }
}
