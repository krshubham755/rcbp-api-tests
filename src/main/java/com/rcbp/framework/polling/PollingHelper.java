package com.rcbp.framework.polling;

import com.rcbp.api.PaymentApi;
import com.rcbp.framework.config.TestConfig;
import io.restassured.response.Response;
import org.awaitility.Awaitility;
import org.awaitility.core.ConditionTimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Polls {@code GET /api/v2/payment/status} until a terminal status is observed or the
 * maximum wait duration is exceeded.
 *
 * <p>Terminal statuses are {@code "success"} and {@code "failed"}.  The RCBP server
 * <em>always</em> returns {@code status=processing} from the confirmation endpoint, so
 * callers must use this helper to obtain the final outcome.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * PollingHelper polling = new PollingHelper();
 * Response finalStatus = polling.pollUntilTerminalStatus("BP-12345", paymentApi);
 * assertThat(finalStatus.jsonPath().getString("data.status")).isEqualTo("success");
 * }</pre>
 */
public final class PollingHelper {

    private static final Logger log = LoggerFactory.getLogger(PollingHelper.class);

    private static final Set<String> TERMINAL_STATUSES = Set.of("success", "failed");

    private final long pollIntervalMs;
    private final int maxWaitSeconds;

    public PollingHelper() {
        TestConfig cfg   = TestConfig.getInstance();
        this.pollIntervalMs  = cfg.getPollIntervalMs();
        this.maxWaitSeconds  = cfg.getPollMaxWaitSeconds();
    }

    public PollingHelper(long pollIntervalMs, int maxWaitSeconds) {
        this.pollIntervalMs = pollIntervalMs;
        this.maxWaitSeconds = maxWaitSeconds;
    }

    /**
     * Polls {@code GET /api/v2/payment/status?orderNumber=...} using the configured interval
     * and default max-wait duration.
     *
     * @param orderNumber the order number to check
     * @param paymentApi  the API layer to use for polling
     * @return the last {@link Response} once a terminal status is observed
     * @throws PollingTimeoutException if terminal status is not reached within {@code maxWaitSeconds}
     */
    public Response pollUntilTerminalStatus(String orderNumber, PaymentApi paymentApi) {
        return pollUntilTerminalStatus(orderNumber, paymentApi, Duration.ofSeconds(maxWaitSeconds));
    }

    /**
     * Polls until a terminal status is observed or {@code maxWait} elapses.
     *
     * @param orderNumber the order number to check
     * @param paymentApi  the API layer to use for polling
     * @param maxWait     maximum duration to wait
     * @return the last {@link Response} once a terminal status is observed
     * @throws PollingTimeoutException if terminal status is not reached within {@code maxWait}
     */
    public Response pollUntilTerminalStatus(
            String orderNumber,
            PaymentApi paymentApi,
            Duration maxWait) {

        log.info("Polling payment status for orderNumber={}, maxWait={}s, interval={}ms",
            orderNumber, maxWait.getSeconds(), pollIntervalMs);

        final Response[] lastResponse = {null};

        try {
            Awaitility.await()
                .pollDelay(Duration.ZERO)
                .pollInterval(Duration.ofMillis(pollIntervalMs))
                .atMost(maxWait)
                .ignoreExceptions()
                .until(() -> {
                    Response resp = paymentApi.getPaymentStatus(orderNumber);
                    lastResponse[0] = resp;

                    String status = resp.jsonPath().getString("data.status");
                    log.debug("Poll — orderNumber={}, status={}", orderNumber, status);

                    return status != null && TERMINAL_STATUSES.contains(status.toLowerCase());
                });
        } catch (ConditionTimeoutException e) {
            String lastStatus = lastResponse[0] != null
                ? lastResponse[0].jsonPath().getString("data.status")
                : "unknown";
            throw new PollingTimeoutException(
                String.format("Order '%s' did not reach a terminal status within %d seconds. Last status: '%s'",
                    orderNumber, maxWait.getSeconds(), lastStatus),
                e
            );
        }

        log.info("Terminal status reached for orderNumber={}: {}",
            orderNumber, lastResponse[0].jsonPath().getString("data.status"));

        return lastResponse[0];
    }

    /**
     * Returns {@code true} if the given status string is a terminal status.
     */
    public static boolean isTerminal(String status) {
        return status != null && TERMINAL_STATUSES.contains(status.toLowerCase());
    }
}
