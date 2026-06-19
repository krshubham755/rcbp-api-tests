package com.rcbp.tests;

import com.rcbp.framework.assertions.RcbpAssertions;
import com.rcbp.models.request.FetchBillRequest;
import com.rcbp.models.request.CustomerParam;
import io.restassured.response.Response;
import org.junit.jupiter.api.*;

import java.util.List;
import java.util.Map;

/**
 * Authentication and authorization test scenarios.
 *
 * <p>These tests verify that:
 * <ul>
 *   <li>Protected endpoints reject requests with no token (HTTP 401)</li>
 *   <li>Protected endpoints reject expired tokens (HTTP 401)</li>
 *   <li>Protected endpoints reject malformed tokens (HTTP 401)</li>
 *   <li>Webhook endpoints accept requests without a token</li>
 *   <li>Valid tokens are accepted across all major endpoint groups</li>
 * </ul>
 */
@Tag("auth")
@DisplayName("Authentication and Authorization Tests")
class AuthTests extends BaseTest {

    private static final String BILLS_FETCH_PATH = "/api/v2/bills/fetch";
    private static final String CATALOGUE_PATH   = "/api/v2/catalogue/billers";

    // ── AT-01: No token on protected endpoint ─────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("AT-01: Accessing a protected endpoint with no token returns 401")
    void test_AT01_noToken_protectedEndpoint_returns401() {
        Response response = client.withoutAuth().get(CATALOGUE_PATH, Map.of("category", "bills"));

        RcbpAssertions.assertUnauthorized(response);
    }

    // ── AT-02: Expired token ───────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("AT-02: Accessing a protected endpoint with an expired token returns 401")
    void test_AT02_expiredToken_protectedEndpoint_returns401() {
        String expiredToken = authHelper.getExpiredToken();

        Response response = client.withToken(expiredToken).get(CATALOGUE_PATH, Map.of("category", "bills"));

        RcbpAssertions.assertUnauthorized(response);
    }

    // ── AT-03: Malformed token ─────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("AT-03: Accessing a protected endpoint with a malformed token returns 401")
    void test_AT03_malformedToken_protectedEndpoint_returns401() {
        String malformedToken = authHelper.getMalformedToken();

        Response response = client.withToken(malformedToken).get(CATALOGUE_PATH, Map.of("category", "bills"));

        RcbpAssertions.assertUnauthorized(response);
    }

    // ── AT-04: Valid token on catalogue ───────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("AT-04: Valid token allows access to catalogue endpoint")
    void test_AT04_validToken_catalogueEndpoint_returns200() {
        Response response = catalogueApi.getBillers("bills");

        // Should be 200, not 401
        Assertions.assertNotEquals(401, response.statusCode(),
            "Valid token should not be rejected");
        Assertions.assertEquals(200, response.statusCode());
    }

    // ── AT-05: Valid token on bills fetch ─────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("AT-05: Valid token allows access to bills/fetch endpoint")
    void test_AT05_validToken_billsFetch_notRejected() {
        FetchBillRequest request = FetchBillRequest.postpaid(
            "test-biller",
            List.of(CustomerParam.consumerAccount("12345"))
        );

        Response response = billsApi.fetchBillAsync(request);

        // 401 would indicate auth failure; any other status is acceptable here
        Assertions.assertNotEquals(401, response.statusCode(),
            "Valid token should be accepted by bills/fetch endpoint");
    }

    // ── AT-06: Valid token on recharge endpoints ───────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("AT-06: Valid token allows access to recharge endpoints")
    void test_AT06_validToken_rechargeEndpoints_notRejected() {
        Response response = rechargeApi.getOperatorsAndStates();

        Assertions.assertNotEquals(401, response.statusCode(),
            "Valid token should be accepted by recharge endpoints");
    }

    // ── AT-07: Valid token on user endpoints ──────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("AT-07: Valid token allows access to user endpoints")
    void test_AT07_validToken_userEndpoints_notRejected() {
        Response response = userApi.getConnections("bills");

        Assertions.assertNotEquals(401, response.statusCode(),
            "Valid token should be accepted by user endpoints");
    }

    // ── AT-08: Valid token on transaction history ──────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("AT-08: Valid token allows access to transaction history endpoint")
    void test_AT08_validToken_transactionHistory_notRejected() {
        Response response = transactionApi.getTransactionHistory();

        Assertions.assertNotEquals(401, response.statusCode(),
            "Valid token should be accepted by transaction endpoints");
    }

    // ── AT-09: Webhook endpoints accept no-token requests ─────────────────────

    @Test
    @Tag("p0")
    @DisplayName("AT-09: POST /webhook/setu with no auth is NOT rejected with 401")
    void test_AT09_webhookSetu_noAuth_notRejectedWith401() {
        Map<String, Object> payload = Map.of(
            "event", "PAYMENT_STATUS",
            "transactionId", "TEST-TXN-WEBHOOK"
        );

        Response response = client.withoutAuth().post("/webhook/setu", payload);

        Assertions.assertNotEquals(401, response.statusCode(),
            "Webhook endpoints must not require authentication");
    }

    @Test
    @Tag("p0")
    @DisplayName("AT-10: POST /webhook/payment-status with no auth is NOT rejected with 401")
    void test_AT10_webhookPaymentStatus_noAuth_notRejectedWith401() {
        Map<String, Object> payload = Map.of(
            "orderNumber", "BP-WEBHOOK-TEST",
            "status", "SUCCESS"
        );

        Response response = client.withoutAuth().post("/webhook/payment-status", payload);

        Assertions.assertNotEquals(401, response.statusCode(),
            "Payment webhook must not require authentication");
    }

    // ── AT-11: Token for different mobile still authenticated ─────────────────

    @Test
    @Tag("p2")
    @DisplayName("AT-11: Token generated for a different mobile is still a valid JWT")
    void test_AT11_tokenForDifferentMobile_isValidJwt_notRejectedByAuth() {
        String tokenForAltMobile = authHelper.getTokenForMobile(config.getAltMobile());

        Response response = client.withToken(tokenForAltMobile)
            .get(CATALOGUE_PATH, Map.of("category", "bills"));

        // Token itself is valid JWT — auth should pass (business logic may differ)
        Assertions.assertNotEquals(401, response.statusCode(),
            "A valid JWT for a different mobile should still be accepted by the auth middleware");
    }

    // ── AT-12: No auth on payment methods ────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("AT-12: GET payment/methods without auth returns 401")
    void test_AT12_paymentMethods_noAuth_returns401() {
        Response response = client.withoutAuth().get(
            "/api/v2/payment/methods",
            Map.of("amount", "1000", "category", "bills")
        );

        RcbpAssertions.assertUnauthorized(response);
    }
}
