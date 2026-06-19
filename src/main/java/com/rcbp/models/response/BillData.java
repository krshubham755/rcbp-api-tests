package com.rcbp.models.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The {@code data} payload from a successful {@code POST /api/v2/bills/fetch} response.
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BillData {

    /** RCBP internal bill ID. Use this as {@code referenceId} in {@code /payment/initiate}. */
    @JsonProperty("billId")
    private String billId;

    /** Bill amount in rupees. */
    @JsonProperty("amount")
    private Double amount;

    /** Due date string (format varies by biller). */
    @JsonProperty("dueDate")
    private String dueDate;

    /** Customer account name as returned by the biller. */
    @JsonProperty("customerName")
    private String customerName;

    /** Biller's own reference number. */
    @JsonProperty("billerRefNum")
    private String billerRefNum;

    /** Bill status as reported by Setu (e.g., {@code "PAYMENT_DUE"}). */
    @JsonProperty("status")
    private String status;

    /** Whether additional payment (above the due amount) is allowed. */
    @JsonProperty("isPayMoreAllowed")
    private Boolean isPayMoreAllowed;

    /** Minimum payable amount (if partial payment is supported). */
    @JsonProperty("minAmount")
    private Double minAmount;

    /** Maximum payable amount. */
    @JsonProperty("maxAmount")
    private Double maxAmount;
}
