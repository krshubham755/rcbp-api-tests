package com.rcbp.flows;

import io.restassured.response.Response;
import lombok.Builder;
import lombok.Data;

/**
 * Captures all intermediate and final responses produced during a complete payment flow.
 *
 * <p>Flow classes return a {@code FlowResult} so that tests can assert against any step.
 */
@Data
@Builder
public class FlowResult {

    // Common steps
    private Response fetchBillResponse;
    private Response initiatePaymentResponse;
    private Response confirmPaymentResponse;
    private Response finalStatusResponse;

    // Prepaid-specific
    private Response operatorsStatesResponse;
    private Response operatorCircleResponse;
    private Response plansResponse;

    // Postpaid/credit-card-specific
    private Response billerDetailsResponse;

    // Derived values (convenience)
    private String billId;
    private String orderNumber;
    private String finalStatus;

    /** Returns {@code true} if the full flow completed with a {@code "success"} payment. */
    public boolean isPaymentSuccessful() {
        return "success".equalsIgnoreCase(finalStatus);
    }
}
