package com.rcbp.models.request;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/v2/payment/initiate}.
 *
 * <p>The {@code referenceId} must be the {@code billId} returned from
 * {@code POST /api/v2/bills/fetch}.
 *
 * <p>The returned {@code orderNumber} will start with:
 * <ul>
 *   <li>{@code "BP-"} for bills and credit-card categories</li>
 *   <li>{@code "RC-"} for mobileprepaid</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InitiatePaymentRequest {

    /** The {@code billId} from a prior {@code /bills/fetch} call. */
    @JsonProperty("referenceId")
    private String referenceId;

    /** Bill category — must match the category used in bill fetch. */
    @JsonProperty("category")
    private String category;

    /**
     * Payment amount in rupees. MUST exactly match the {@code amount} from the FetchBill
     * response. Any discrepancy will result in a business error.
     */
    @JsonProperty("amount")
    private Double amount;

    /** Number of Popcoins to redeem (0 if not using coins). */
    @JsonProperty("coinsUsed")
    @Builder.Default
    private Integer coinsUsed = 0;

    /** Plan ID (required for prepaid recharge). */
    @JsonProperty("planId")
    private String planId;

    /** Bill ID (required for postpaid / credit card). */
    @JsonProperty("billId")
    private String billId;

    // ── Factory methods ────────────────────────────────────────────────────────

    public static InitiatePaymentRequest prepaid(String referenceId, double amount, String planId) {
        return InitiatePaymentRequest.builder()
            .referenceId(referenceId)
            .category("mobileprepaid")
            .amount(amount)
            .planId(planId)
            .coinsUsed(0)
            .build();
    }

    public static InitiatePaymentRequest postpaid(String referenceId, double amount, String billId) {
        return InitiatePaymentRequest.builder()
            .referenceId(referenceId)
            .category("bills")
            .amount(amount)
            .billId(billId)
            .coinsUsed(0)
            .build();
    }

    public static InitiatePaymentRequest creditCard(String referenceId, double amount, String billId) {
        return InitiatePaymentRequest.builder()
            .referenceId(referenceId)
            .category("creditCard")
            .amount(amount)
            .billId(billId)
            .coinsUsed(0)
            .build();
    }
}
