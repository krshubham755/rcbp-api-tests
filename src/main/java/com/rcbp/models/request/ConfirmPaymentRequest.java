package com.rcbp.models.request;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/v2/payment/confirmation}.
 *
 * <p><strong>Important</strong>: This endpoint ALWAYS returns {@code status=processing}.
 * Callers MUST poll {@code GET /api/v2/payment/status?orderNumber=...} to obtain the
 * final payment outcome.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ConfirmPaymentRequest {

    /** The order number obtained from {@code /payment/initiate} (starts with BP- or RC-). */
    @JsonProperty("orderNumber")
    private String orderNumber;

    /** Gateway payment reference ID returned after the payment instrument is charged. */
    @JsonProperty("paymentReferenceId")
    private String paymentReferenceId;

    /**
     * Payment mode used. Common values: {@code "UPI"}, {@code "CARD"}, {@code "NETBANKING"},
     * {@code "WALLET"}, {@code "CASH"}.
     */
    @JsonProperty("paymentMode")
    private String paymentMode;

    /** Actual amount paid by the user (must match order amount). */
    @JsonProperty("paymentAmount")
    private Double paymentAmount;

    /** Number of Popcoins redeemed (0 if none). */
    @JsonProperty("coinsUsed")
    @Builder.Default
    private Integer coinsUsed = 0;

    /** User's mobile number. */
    @JsonProperty("mobileNumber")
    private String mobileNumber;

    /** Cash amount paid (if payment mode is CASH; otherwise 0 or null). */
    @JsonProperty("cashAmountPaid")
    @Builder.Default
    private Double cashAmountPaid = 0.0;

    // ── Factory methods ────────────────────────────────────────────────────────

    public static ConfirmPaymentRequest upi(
            String orderNumber,
            String paymentReferenceId,
            double amount,
            String mobileNumber) {
        return ConfirmPaymentRequest.builder()
            .orderNumber(orderNumber)
            .paymentReferenceId(paymentReferenceId)
            .paymentMode("UPI")
            .paymentAmount(amount)
            .mobileNumber(mobileNumber)
            .coinsUsed(0)
            .cashAmountPaid(0.0)
            .build();
    }

    public static ConfirmPaymentRequest card(
            String orderNumber,
            String paymentReferenceId,
            double amount,
            String mobileNumber) {
        return ConfirmPaymentRequest.builder()
            .orderNumber(orderNumber)
            .paymentReferenceId(paymentReferenceId)
            .paymentMode("CARD")
            .paymentAmount(amount)
            .mobileNumber(mobileNumber)
            .coinsUsed(0)
            .cashAmountPaid(0.0)
            .build();
    }
}
