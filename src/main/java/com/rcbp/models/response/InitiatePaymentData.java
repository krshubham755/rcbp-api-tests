package com.rcbp.models.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The {@code data} payload from a successful {@code POST /api/v2/payment/initiate} response.
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class InitiatePaymentData {

    /**
     * RCBP order number. Prefix rules:
     * <ul>
     *   <li>{@code "BP-"} for bills and credit-card categories</li>
     *   <li>{@code "RC-"} for mobileprepaid</li>
     * </ul>
     */
    @JsonProperty("orderNumber")
    private String orderNumber;

    /** Payment gateway's internal order ID. */
    @JsonProperty("gatewayOrderId")
    private String gatewayOrderId;

    /** Amount for which the order was created. */
    @JsonProperty("amount")
    private Double amount;
}
