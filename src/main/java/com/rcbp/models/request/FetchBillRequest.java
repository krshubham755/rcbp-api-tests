package com.rcbp.models.request;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request body for {@code POST /api/v2/bills/fetch}.
 *
 * <p>For bills and credit-card categories, the server polls Setu asynchronously for up to 10 s.
 * For mobileprepaid, the response is synchronous and fast.
 *
 * <p>The returned {@code billId} must be used as the {@code referenceId} in
 * {@link InitiatePaymentRequest}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FetchBillRequest {

    /** RCBP biller ID (from catalogue). */
    @JsonProperty("billerId")
    private String billerId;

    /** Optional plan ID (required for prepaid recharge). */
    @JsonProperty("planId")
    private String planId;

    /** Customer identifiers for the biller (e.g., mobile number, account number). */
    @JsonProperty("customerParams")
    private List<CustomerParam> customerParams;

    /**
     * Bill category. One of: {@code "bills"}, {@code "mobileprepaid"}, {@code "creditCard"},
     * {@code "fastag"}.
     */
    @JsonProperty("category")
    private String category;

    /** Optional human-readable nickname for the connection. */
    @JsonProperty("nickname")
    private String nickname;

    /** Pre-filled amount (optional; server may override from Setu response). */
    @JsonProperty("amount")
    private Double amount;

    /**
     * Optional existing connection ID (if the user has a saved connection for this biller).
     */
    @JsonProperty("connectionId")
    private String connectionId;

    /**
     * Payment exactness. For credit card, must be {@code "EXACT"}.
     */
    @JsonProperty("exactness")
    private String exactness;

    /** Optional customer name. */
    @JsonProperty("customerName")
    private String customerName;

    // ── Factory methods ────────────────────────────────────────────────────────

    /** Creates a prepaid recharge fetch request. */
    public static FetchBillRequest prepaid(String billerId, String planId, String mobileNumber) {
        return FetchBillRequest.builder()
            .billerId(billerId)
            .planId(planId)
            .category("mobileprepaid")
            .customerParams(List.of(CustomerParam.mobile(mobileNumber)))
            .build();
    }

    /** Creates a postpaid bill fetch request. */
    public static FetchBillRequest postpaid(String billerId, List<CustomerParam> params) {
        return FetchBillRequest.builder()
            .billerId(billerId)
            .category("bills")
            .customerParams(params)
            .build();
    }

    /** Creates a credit card bill fetch request. Mobile MUST match the JWT user's mobile. */
    public static FetchBillRequest creditCard(String billerId, String mobileNumber) {
        return FetchBillRequest.builder()
            .billerId(billerId)
            .category("creditCard")
            .exactness("EXACT")
            .customerParams(List.of(CustomerParam.mobile(mobileNumber)))
            .build();
    }
}
