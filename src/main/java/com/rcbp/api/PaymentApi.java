package com.rcbp.api;

import com.rcbp.framework.client.RcbpClient;
import com.rcbp.models.request.ConfirmPaymentRequest;
import com.rcbp.models.request.InitiatePaymentRequest;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * API layer for payment-related endpoints.
 *
 * <ul>
 *   <li>{@code GET  /api/v2/payment/methods}</li>
 *   <li>{@code POST /api/v2/payment/initiate}</li>
 *   <li>{@code POST /api/v2/payment/confirmation}</li>
 *   <li>{@code GET  /api/v2/payment/status}</li>
 *   <li>{@code GET  /api/v2/payment/bin}</li>
 *   <li>{@code POST /api/v2/payment/cancel}</li>
 * </ul>
 *
 * <p><strong>Critical</strong>: {@link #confirmPayment(ConfirmPaymentRequest)} ALWAYS returns
 * {@code status=processing}. Use {@link #getPaymentStatus(String)} in a polling loop to obtain
 * the final outcome.
 */
public class PaymentApi {

    private static final Logger log = LoggerFactory.getLogger(PaymentApi.class);

    private static final String BASE = "/api/v2/payment";

    private final RcbpClient client;

    public PaymentApi(RcbpClient client) {
        this.client = client;
    }

    /**
     * Returns available payment methods for an amount and category.
     *
     * @param amount   the payment amount in rupees
     * @param category the bill category
     */
    public Response getPaymentMethods(double amount, String category) {
        log.debug("GET payment/methods — amount={}, category={}", amount, category);
        return client.withAuth().get(
            BASE + "/methods",
            Map.of("amount", String.valueOf(amount), "category", category)
        );
    }

    /**
     * Initiates a payment order. Returns an {@code orderNumber} starting with
     * {@code "BP-"} (bills/creditCard) or {@code "RC-"} (prepaid).
     */
    public Response initiatePayment(InitiatePaymentRequest request) {
        log.debug("POST payment/initiate — referenceId={}, category={}, amount={}",
            request.getReferenceId(), request.getCategory(), request.getAmount());
        return client.withAuth().post(BASE + "/initiate", request);
    }

    /**
     * Confirms a payment. ALWAYS returns {@code status=processing} regardless of the actual
     * payment outcome. Use {@link #getPaymentStatus(String)} to determine final status.
     */
    public Response confirmPayment(ConfirmPaymentRequest request) {
        log.debug("POST payment/confirmation — orderNumber={}", request.getOrderNumber());
        return client.withAuth().post(BASE + "/confirmation", request);
    }

    /**
     * Polls the current payment status for the given order number.
     * Terminal statuses are {@code "success"} and {@code "failed"}.
     *
     * @param orderNumber the order number (BP-... or RC-...)
     */
    public Response getPaymentStatus(String orderNumber) {
        log.debug("GET payment/status — orderNumber={}", orderNumber);
        return client.withAuth().get(
            BASE + "/status",
            Map.of("orderNumber", orderNumber)
        );
    }

    /**
     * Returns card issuer information for a given BIN (first 6 digits of card number).
     *
     * @param iin the first 6 digits of the card
     */
    public Response getCardBin(String iin) {
        log.debug("GET payment/bin — iin={}", iin);
        return client.withAuth().get(BASE + "/bin", Map.of("iin", iin));
    }

    /**
     * Cancels a pending payment order.
     *
     * @param orderNumber the order number to cancel
     */
    public Response cancelPayment(String orderNumber) {
        log.debug("POST payment/cancel — orderNumber={}", orderNumber);
        return client.withAuth().post(BASE + "/cancel", Map.of("orderNumber", orderNumber));
    }

    // ── Webhook (no auth) ──────────────────────────────────────────────────────

    /**
     * Delivers a payment status webhook. No auth header is sent (webhook endpoints are public).
     */
    public Response sendPaymentWebhook(Object payload) {
        log.debug("POST webhook/payment-status");
        return client.withoutAuth().post("/webhook/payment-status", payload);
    }

    /**
     * Delivers a Setu status webhook. No auth header is sent.
     */
    public Response sendSetuWebhook(Object payload) {
        log.debug("POST webhook/setu");
        return client.withoutAuth().post("/webhook/setu", payload);
    }
}
