package com.rcbp.models.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The {@code data} payload from {@code GET /api/v2/payment/status} and
 * {@code POST /api/v2/payment/confirmation}.
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentStatusData {

    /** The RCBP order number. */
    @JsonProperty("orderNumber")
    private String orderNumber;

    /**
     * Payment status. Possible values:
     * <ul>
     *   <li>{@code "processing"} — always returned by confirmation endpoint</li>
     *   <li>{@code "success"} — terminal success (from status poll)</li>
     *   <li>{@code "failed"} — terminal failure (from status poll)</li>
     *   <li>{@code "pending"} — intermediate state</li>
     * </ul>
     */
    @JsonProperty("status")
    private String status;

    /** Human-readable status message. */
    @JsonProperty("message")
    private String message;

    /** Amount transacted. */
    @JsonProperty("amount")
    private Double amount;

    /** Payment mode used (UPI, CARD, etc.). */
    @JsonProperty("paymentMode")
    private String paymentMode;

    /** Timestamp of the transaction (ISO-8601 string). */
    @JsonProperty("transactionTime")
    private String transactionTime;

    /** Whether this is a terminal status. */
    public boolean isTerminal() {
        return "success".equalsIgnoreCase(status) || "failed".equalsIgnoreCase(status);
    }

    /** Whether payment succeeded. */
    public boolean isSuccess() {
        return "success".equalsIgnoreCase(status);
    }
}
