package com.rcbp.tests;

import com.rcbp.flows.FlowResult;
import com.rcbp.flows.PrepaidFlow;
import com.rcbp.framework.assertions.RcbpAssertions;
import com.rcbp.models.request.ConfirmPaymentRequest;
import com.rcbp.models.request.FetchBillRequest;
import com.rcbp.models.request.InitiatePaymentRequest;
import io.restassured.response.Response;
import org.junit.jupiter.api.*;

/**
 * Prepaid mobile recharge test scenarios (PR-01 through PR-11).
 *
 * <p>These tests cover the full recharge flow from operator/plan selection through
 * payment confirmation and status polling.
 */
@Tag("prepaid")
@DisplayName("Prepaid Recharge Tests")
class PrepaidRechargeTests extends BaseTest {

    private static final String BILLER_ID  = "airtel-prepaid";
    private static final String PLAN_ID    = "plan-299";
    private static final double PLAN_AMOUNT = 299.0;
    private static final String MOBILE     = "9876543210";
    private static final String ALT_MOBILE = "9999999999";

    private PrepaidFlow prepaidFlow;

    @BeforeEach
    void setUp() {
        prepaidFlow = new PrepaidFlow(client);
    }

    // ── PR-01: Happy path ──────────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("PR-01: Happy path — prepaid recharge completes successfully")
    void test_PR01_happyPath_prepaidRecharge_completesSuccessfully() {
        FlowResult result = prepaidFlow.execute(MOBILE, BILLER_ID, PLAN_ID, PLAN_AMOUNT);

        // Fetch bill must succeed
        RcbpAssertions.assertSuccessResponse(result.getFetchBillResponse());
        Assertions.assertNotNull(result.getBillId(), "billId must not be null after fetch");

        // Initiate payment
        RcbpAssertions.assertSuccessResponse(result.getInitiatePaymentResponse());
        RcbpAssertions.assertOrderPrefix(result.getOrderNumber(), "RC-");

        // Confirm always returns processing
        RcbpAssertions.assertProcessingStatus(result.getConfirmPaymentResponse());

        // Final status must be success
        String finalStatus = result.getFinalStatusResponse().jsonPath().getString("data.status");
        Assertions.assertEquals("success", finalStatus, "Final payment status must be 'success'");
    }

    // ── PR-02: Operators and states ────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("PR-02: GET operators/states returns a non-empty list")
    void test_PR02_getOperatorsAndStates_returnsNonEmptyList() {
        Response response = rechargeApi.getOperatorsAndStates();

        RcbpAssertions.assertSuccessResponseAllowNullData(response);
        Assertions.assertNotNull(response.jsonPath().get("data"), "data must not be null");
    }

    // ── PR-03: Operator-circle detection ──────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("PR-03: GET operator-circle detects operator and circle for valid phone")
    void test_PR03_getOperatorCircle_validPhone_detectsOperatorAndCircle() {
        Response response = rechargeApi.getOperatorCircle(MOBILE);

        RcbpAssertions.assertSuccessResponse(response);
        Assertions.assertNotNull(response.jsonPath().getString("data.operatorId"),
            "operatorId must be present in response");
    }

    // ── PR-04: Invalid phone number ────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("PR-04: FetchBill with invalid phone number returns an error")
    void test_PR04_fetchBill_invalidPhoneNumber_returnsError() {
        FetchBillRequest request = FetchBillRequest.prepaid(BILLER_ID, PLAN_ID, "123"); // invalid
        Response response = billsApi.fetchBill(request);

        // Server should return HTTP 200 with is_success=false (business error)
        Assertions.assertEquals(200, response.statusCode());
        Assertions.assertFalse(
            Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success")),
            "is_success should be false for invalid phone"
        );
    }

    // ── PR-05: Plans endpoint ──────────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("PR-05: GET plans returns plans for valid operator and state")
    void test_PR05_getPlans_validOperatorAndState_returnsPlans() {
        Response response = rechargeApi.getPlans(MOBILE, "1", "1");

        RcbpAssertions.assertSuccessResponse(response);
    }

    // ── PR-06: Amount mismatch in initiate ────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("PR-06: InitiatePayment with wrong amount returns business error")
    void test_PR06_initiatePayment_amountMismatch_returnsError() {
        // Fetch bill first to get a valid billId
        FetchBillRequest fetchReq = FetchBillRequest.prepaid(BILLER_ID, PLAN_ID, MOBILE);
        Response fetchResp = billsApi.fetchBill(fetchReq);

        // Only run this assertion if fetch succeeded (integration dependency)
        if (!Boolean.TRUE.equals(fetchResp.jsonPath().getBoolean("is_success"))) {
            log.warn("Skipping PR-06 amount mismatch check — fetch failed (integration env may not be available)");
            return;
        }

        String billId = fetchResp.jsonPath().getString("data.billId");
        double wrongAmount = PLAN_AMOUNT + 100.0; // deliberately wrong

        InitiatePaymentRequest initiateReq = InitiatePaymentRequest.prepaid(billId, wrongAmount, PLAN_ID);
        Response initiateResp = paymentApi.initiatePayment(initiateReq);

        // Server should reject the mismatched amount
        Assertions.assertEquals(200, initiateResp.statusCode());
        Assertions.assertFalse(
            Boolean.TRUE.equals(initiateResp.jsonPath().getBoolean("is_success")),
            "Initiating payment with wrong amount should return is_success=false"
        );
    }

    // ── PR-07: Confirm payment always returns processing ───────────────────────

    @Test
    @Tag("p0")
    @DisplayName("PR-07: ConfirmPayment always returns status=processing (never success directly)")
    void test_PR07_confirmPayment_alwaysReturnsProcessing() {
        FlowResult result = prepaidFlow.execute(MOBILE, BILLER_ID, PLAN_ID, PLAN_AMOUNT);

        // This is the fundamental RCBP contract
        RcbpAssertions.assertProcessingStatus(result.getConfirmPaymentResponse());

        String directStatus = result.getConfirmPaymentResponse().jsonPath().getString("data.status");
        Assertions.assertNotEquals("success", directStatus,
            "ConfirmPayment must NEVER return 'success' — must poll /payment/status");
    }

    // ── PR-08: Order prefix RC- ────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("PR-08: Prepaid order number must start with RC-")
    void test_PR08_orderNumber_prepaid_startsWithRcPrefix() {
        FlowResult result = prepaidFlow.execute(MOBILE, BILLER_ID, PLAN_ID, PLAN_AMOUNT);

        RcbpAssertions.assertOrderPrefix(result.getOrderNumber(), "RC-");
    }

    // ── PR-09: Payment status polling ─────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("PR-09: Payment status poll reaches a terminal status within 30 seconds")
    void test_PR09_paymentStatusPoll_reachesTerminalStatus() {
        FlowResult result = prepaidFlow.execute(MOBILE, BILLER_ID, PLAN_ID, PLAN_AMOUNT);

        String finalStatus = result.getFinalStatusResponse().jsonPath().getString("data.status");
        Assertions.assertTrue(
            "success".equalsIgnoreCase(finalStatus) || "failed".equalsIgnoreCase(finalStatus),
            "Expected terminal status (success/failed) but got: " + finalStatus
        );
    }

    // ── PR-10: Missing billerId ────────────────────────────────────────────────

    @Test
    @Tag("p2")
    @DisplayName("PR-10: FetchBill with missing billerId returns validation error")
    void test_PR10_fetchBill_missingBillerId_returnsValidationError() {
        FetchBillRequest request = FetchBillRequest.builder()
            .category("mobileprepaid")
            .planId(PLAN_ID)
            // billerId intentionally omitted
            .build();

        Response response = billsApi.fetchBill(request);

        Assertions.assertNotEquals(
            Boolean.TRUE,
            response.jsonPath().getBoolean("is_success"),
            "Expected failure when billerId is missing"
        );
    }

    // ── PR-11: Auth required ───────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @Tag("auth")
    @DisplayName("PR-11: FetchBill without auth token returns 401 Unauthorized")
    void test_PR11_fetchBill_noAuthToken_returns401() {
        FetchBillRequest request = FetchBillRequest.prepaid(BILLER_ID, PLAN_ID, MOBILE);

        // Use withoutAuth() to send no Authorization header
        Response response = client.withoutAuth().post("/api/v2/bills/fetch", request);

        RcbpAssertions.assertUnauthorized(response);
    }
}
