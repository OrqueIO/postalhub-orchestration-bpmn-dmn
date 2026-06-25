package io.orqueio.example.postalhub.orchestrator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main application for Maileva Saga Orchestrator Service.
 * Manages the orchestration of postal dispatch process using OrqueIO and Kafka.
 */
@SpringBootApplication
public class PostalHubOrchestratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(PostalHubOrchestratorApplication.class, args);
    }
}
