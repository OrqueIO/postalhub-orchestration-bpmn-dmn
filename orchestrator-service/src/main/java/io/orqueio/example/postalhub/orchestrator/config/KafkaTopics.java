package io.orqueio.example.postalhub.orchestrator.config;

/**
 * Centralized definition of Kafka topics used in the orchestration.
 */
public final class KafkaTopics {

    // Production Service Topics
    public static final String PRODUCTION_COMMAND = "postalhub.production.command";
    public static final String PRODUCTION_REPLY = "postalhub.production.reply";

    // Shipping Service Topics
    public static final String SHIPPING_COMMAND = "postalhub.shipping.command";
    public static final String SHIPPING_REPLY = "postalhub.shipping.reply";

    // Billing Service Topics
    public static final String BILLING_COMMAND = "postalhub.billing.command";
    public static final String BILLING_REPLY = "postalhub.billing.reply";

    // Archive Service Topics (for future use - Phase 2)
    // public static final String ARCHIVE_COMMAND = "postalhub.archive.command";
    // public static final String ARCHIVE_REPLY = "postalhub.archive.reply";

    private KafkaTopics() {
        // Utility class
    }
}
