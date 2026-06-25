package io.orqueio.example.postalhub.orchestrator.pricing.exception;

/**
 * Business rule violation detected during pricing evaluation.
 *
 * Carries two distinct pieces of information:
 *   - message    : human-readable explanation (for logs and API responses)
 *   - errorCode  : machine-readable code (for BPMN routing and client handling)
 *                  All valid codes are listed in {@link PricingErrorCodes}.
 */
public class BusinessException extends RuntimeException {

    private final String errorCode;

    public BusinessException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }

    /**
     * Includes the errorCode in the string representation so that a plain
     * {@code log.error("{}", e)} shows both code and message without requiring
     * the caller to explicitly reference {@link #getErrorCode()}.
     */
    @Override
    public String toString() {
        return "BusinessException[" + errorCode + "] " + getMessage();
    }
}
