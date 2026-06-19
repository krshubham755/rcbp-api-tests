package com.rcbp.framework.polling;

/**
 * Thrown when {@link PollingHelper} cannot observe a terminal payment status
 * within the configured maximum wait duration.
 */
public class PollingTimeoutException extends RuntimeException {

    public PollingTimeoutException(String orderNumber, long maxWaitSeconds) {
        super(String.format(
            "Order '%s' did not reach a terminal status (success/failed) within %d seconds",
            orderNumber, maxWaitSeconds
        ));
    }

    public PollingTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
