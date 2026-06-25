package io.orqueio.example.postalhub.orchestrator.exception.formatting;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Modern template engine for formatting error messages with named placeholders.
 *
 * <p>Uses named placeholders in the format {key} instead of positional %s placeholders.
 * This provides better readability and maintainability.
 *
 * <p>Example:
 * <pre>
 * String template = "[shipmentId={shipmentId}, clientId={clientId}] {message}";
 * String result = MessageTemplate.format(template,
 *     "shipmentId", "SHIP-001",
 *     "clientId", "CLIENT-001",
 *     "message", "Error occurred"
 * );
 * // Result: "[shipmentId=SHIP-001, clientId=CLIENT-001] Error occurred"
 * </pre>
 *
 * @author OrqueIO Team
 * @version 2.0 - Modern template approach
 */
public class MessageTemplate {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([^}]+)}");

    /**
     * Formats a template string by replacing named placeholders with values.
     *
     * <p>Placeholders are in the format {key}. Any placeholder without a matching
     * value will be left as-is in the output.
     *
     * @param template the template string with {key} placeholders
     * @param params key-value pairs (must be even number of arguments)
     * @return formatted string with placeholders replaced
     * @throws IllegalArgumentException if params length is odd
     */
    public static String format(String template, Object... params) {
        if (params.length % 2 != 0) {
            throw new IllegalArgumentException("Parameters must be key-value pairs (even number of arguments)");
        }

        // Build map from varargs
        Map<String, Object> values = new HashMap<>();
        for (int i = 0; i < params.length; i += 2) {
            String key = params[i].toString();
            Object value = params[i + 1];
            values.put(key, value != null ? value.toString() : "null");
        }

        return format(template, values);
    }

    /**
     * Formats a template string by replacing named placeholders with values from a map.
     *
     * @param template the template string with {key} placeholders
     * @param values map of placeholder keys to replacement values
     * @return formatted string with placeholders replaced
     */
    public static String format(String template, Map<String, Object> values) {
        if (template == null) {
            return "";
        }

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            String key = matcher.group(1);
            Object value = values.get(key);
            String replacement = value != null ? value.toString() : "{" + key + "}";
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }

        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Builder for constructing context-aware error messages.
     *
     * <p>Provides a fluent API for building error messages with functional context.
     *
     * <p>Example:
     * <pre>
     * String message = MessageTemplate.builder()
     *     .withShipmentId("SHIP-001")
     *     .withClientId("CLIENT-001")
     *     .withMessage("Pricing calculation failed")
     *     .build();
     * </pre>
     */
    public static class Builder {
        private final Map<String, Object> context = new HashMap<>();
        private String template = "[shipmentId={shipmentId}, clientId={clientId}] {message}";

        /**
         * Sets a custom template (optional).
         *
         * @param template the template string
         * @return this builder
         */
        public Builder withTemplate(String template) {
            this.template = template;
            return this;
        }

        /**
         * Sets the shipment ID context.
         *
         * @param shipmentId the shipment ID
         * @return this builder
         */
        public Builder withShipmentId(String shipmentId) {
            context.put("shipmentId", shipmentId != null ? shipmentId : "UNKNOWN");
            return this;
        }

        /**
         * Sets the client ID context.
         *
         * @param clientId the client ID
         * @return this builder
         */
        public Builder withClientId(String clientId) {
            context.put("clientId", clientId != null ? clientId : "UNKNOWN");
            return this;
        }

        /**
         * Sets the document path context.
         *
         * @param documentPath the document path
         * @return this builder
         */
        public Builder withDocumentPath(String documentPath) {
            context.put("documentPath", documentPath);
            return this;
        }

        /**
         * Sets the error message.
         *
         * @param message the error message
         * @return this builder
         */
        public Builder withMessage(String message) {
            context.put("message", message);
            return this;
        }

        /**
         * Adds a custom context parameter.
         *
         * @param key the parameter key
         * @param value the parameter value
         * @return this builder
         */
        public Builder with(String key, Object value) {
            context.put(key, value);
            return this;
        }

        /**
         * Builds the final formatted message.
         *
         * @return formatted message string
         */
        public String build() {
            return MessageTemplate.format(template, context);
        }
    }

    /**
     * Creates a new message builder.
     *
     * @return a new Builder instance
     */
    public static Builder builder() {
        return new Builder();
    }
}
