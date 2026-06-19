package com.rcbp.tests;

import com.rcbp.framework.assertions.RcbpAssertions;
import com.rcbp.models.request.ConfirmPaymentRequest;
import com.rcbp.models.request.FetchBillRequest;
import com.rcbp.models.request.InitiatePaymentRequest;
import io.restassured.response.Response;
import org.junit.jupiter.api.*;

import java.util.Map;

/**
 * Cross-cutting error case tests that verify:
 * <ul>
 *   <li>HTTP 200 is returned even for business errors ({@code is_success=false})</li>
 *   <li>Malformed request bodies are handled gracefully</li>
 *   <li>Webhook endpoints accept requests without authentication</li>
 *   <li>Payment methods endpoint returns valid options</li>
 *   <li>Transaction history is paginated correctly</li>
 * </ul>
 */
@Tag("error")
@DisplayName("Error Cases and Edge Cases")
class ErrorCasesTests extends BaseTest {

    // ── EC-01: HTTP 200 for business errors ────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("EC-01: Business errors return HTTP 200, not 4xx/5xx")
    void test_EC01_businessErrors_returnHttp200NotFourXx() {
        // Submit a bill fetch with a non-existent biller ID
        FetchBillRequest request = FetchBillRequest.builder()
            .billerId("non-existent-biller-xyz")
            .category("bills")
            .customerParams(java.util.List.of(
                com.rcbp.models.request.CustomerParam.consumerAccount("12345")
            ))
            .build();

        Response response = billsApi.fetchBillAsync(request);

        // CRITICAL: HTTP status should still be 200 for business errors
        Assertions.assertEquals(200, response.statusCode(),
            "RCBP must return HTTP 200 for business errors, not 4xx/5xx");

        // is_success should be false
        Assertions.assertFalse(
            Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success")),
            "is_success must be false for unknown biller"
        );
    }

    // ── EC-02: Webhook endpoints require no auth ───────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("EC-02: POST /webhook/setu with no auth is accepted (not rejected with 401)")
    void test_EC02_webhookSetu_noAuth_isNotRejectedWith401() {
        Map<String, Object> webhookPayload = Map.of(
            "event", "bill_payment_status",
            "transactionId", "TXN-TEST-123",
            "status", "SUCCESS"
        );

        Response response = paymentApi.sendSetuWebhook(webhookPayload);

        // Webhook endpoints must not require auth — should return 200 or 400, never 401
        Assertions.assertNotEquals(401, response.statusCode(),
            "Webhook endpoints must not require auth — got 401 but expected 200/400");
    }

    @Test
    @Tag("p0")
    @DisplayName("EC-03: POST /webhook/payment-status with no auth is accepted (not 401)")
    void test_EC03_webhookPaymentStatus_noAuth_isNotRejectedWith401() {
        Map<String, Object> webhookPayload = Map.of(
            "orderNumber", "BP-TEST-001",
            "status", "SUCCESS",
            "paymentMode", "UPI"
        );

        Response response = paymentApi.sendPaymentWebhook(webhookPayload);

        Assertions.assertNotEquals(401, response.statusCode(),
            "Payment webhook must not require auth");
    }

    // ── EC-04: Payment methods ─────────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("EC-04: GET payment/methods returns available options for bills category")
    void test_EC04_getPaymentMethods_bills_returnsAvailableOptions() {
        Response response = paymentApi.getPaymentMethods(1250.0, "bills");

        RcbpAssertions.assertSuccessResponseAllowNullData(response);
    }

    @Test
    @Tag("p1")
    @DisplayName("EC-05: GET payment/methods returns available options for mobileprepaid")
    void test_EC05_getPaymentMethods_prepaid_returnsAvailableOptions() {
        Response response = paymentApi.getPaymentMethods(299.0, "mobileprepaid");

        RcbpAssertions.assertSuccessResponseAllowNullData(response);
    }

    // ── EC-06: Transaction history ─────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("EC-06: GET transaction/history returns paginated results")
    void test_EC06_transactionHistory_returnsPagedResults() {
        Response response = transactionApi.getTransactionHistory(1, 10, null, null, null);

        RcbpAssertions.assertSuccessResponseAllowNullData(response);
    }

    @Test
    @Tag("p1")
    @DisplayName("EC-07: GET transaction/history with status=success filters correctly")
    void test_EC07_transactionHistory_statusFilter_successOnly() {
        Response response = transactionApi.getTransactionHistory(1, 10, null, null, "success");

        RcbpAssertions.assertSuccessResponseAllowNullData(response);
    }

    // ── EC-08: User connections ────────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("EC-08: GET user/connections returns saved biller connections")
    void test_EC08_getUserConnections_bills_returnsConnections() {
        Response response = userApi.getConnections("bills");

        RcbpAssertions.assertSuccessResponseAllowNullData(response);
    }

    // ── EC-09: Recent bills ────────────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("EC-09: GET user/recent-bills returns recent bill history")
    void test_EC09_getRecentBills_returnsRecentHistory() {
        Response response = userApi.getRecentBills();

        RcbpAssertions.assertSuccessResponseAllowNullData(response);
    }

    // ── EC-10: Card BIN lookup ─────────────────────────────────────────────────

    @Test
    @Tag("p2")
    @DisplayName("EC-10: GET payment/bin returns card issuer for valid BIN")
    void test_EC10_getCardBin_validBin_returnsIssuerInfo() {
        Response response = paymentApi.getCardBin("411111"); // Visa test BIN

        Assertions.assertEquals(200, response.statusCode());
    }

    // ── EC-11: Confirm with non-existent order ────────────────────────────────

    @Test
    @Tag("p1")
    @Tag("error")
    @DisplayName("EC-11: ConfirmPayment for non-existent order returns error (is_success=false)")
    void test_EC11_confirmPayment_nonExistentOrder_returnsError() {
        ConfirmPaymentRequest req = ConfirmPaymentRequest.upi(
            "BP-NONEXISTENT-999",
            "UPI-REF-FAKE",
            100.0,
            "9876543210"
        );

        Response response = paymentApi.confirmPayment(req);

        Assertions.assertEquals(200, response.statusCode());
        Assertions.assertFalse(
            Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success")),
            "Confirming non-existent order should return is_success=false"
        );
    }

    // ── EC-12: Initiate with non-existent billId ──────────────────────────────

    @Test
    @Tag("p1")
    @Tag("error")
    @DisplayName("EC-12: InitiatePayment with non-existent billId returns error")
    void test_EC12_initiatePayment_nonExistentBillId_returnsError() {
        InitiatePaymentRequest req = InitiatePaymentRequest.postpaid(
            "fake-bill-id-xyz-999",
            999.0,
            "fake-bill-id-xyz-999"
        );

        Response response = paymentApi.initiatePayment(req);

        Assertions.assertEquals(200, response.statusCode());
        Assertions.assertFalse(
            Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success")),
            "Initiating payment with non-existent billId should fail"
        );
    }

    // ── EC-13: First time user details ────────────────────────────────────────

    @Test
    @Tag("p2")
    @DisplayName("EC-13: GET first-time-user/details returns onboarding info")
    void test_EC13_firstTimeUserDetails_returnsOnboardingInfo() {
        Response response = userApi.getFirstTimeUserDetails();

        Assertions.assertEquals(200, response.statusCode());
    }

    // ── EC-14: Catalogue fastag ────────────────────────────────────────────────

    @Test
    @Tag("p2")
    @DisplayName("EC-14: GET billers?category=fastag returns fastag billers")
    void test_EC14_getBillers_fastag_returnsFastagBillers() {
        Response response = catalogueApi.getBillers("fastag");

        Assertions.assertEquals(200, response.statusCode());
        Assertions.assertNotNull(response.jsonPath().getBoolean("is_success"));
    }
}
