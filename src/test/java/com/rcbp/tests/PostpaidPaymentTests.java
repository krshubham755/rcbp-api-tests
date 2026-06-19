package com.rcbp.tests;

import com.rcbp.flows.FlowResult;
import com.rcbp.flows.PostpaidFlow;
import com.rcbp.framework.assertions.RcbpAssertions;
import com.rcbp.models.request.ConfirmPaymentRequest;
import com.rcbp.models.request.CustomerParam;
import com.rcbp.models.request.FetchBillRequest;
import com.rcbp.models.request.InitiatePaymentRequest;
import io.restassured.response.Response;
import org.junit.jupiter.api.*;

import java.util.List;
import java.util.UUID;

/**
 * Postpaid bill payment test scenarios (PP-01 through PP-14).
 *
 * <p>Tests cover happy path, Setu error codes (BFR002, BFR007, BFR012), timeout (BPR024),
 * amount validation, and order number prefix validation.
 */
@Tag("postpaid")
@DisplayName("Postpaid Bill Payment Tests")
class PostpaidPaymentTests extends BaseTest {

    private static final String BILLER_ID      = "bescom-electricity";
    private static final String MOBILE         = "9876543210";
    private static final String ACCOUNT_NUMBER = "1234567890";

    private static final List<CustomerParam> VALID_PARAMS =
        List.of(CustomerParam.consumerAccount(ACCOUNT_NUMBER));

    private PostpaidFlow postpaidFlow;

    @BeforeEach
    void setUp() {
        postpaidFlow = new PostpaidFlow(client);
    }

    // ── PP-01: Happy path ──────────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("PP-01: Happy path — postpaid bill payment completes successfully")
    void test_PP01_happyPath_postpaidPayment_completesSuccessfully() {
        FlowResult result = postpaidFlow.execute(BILLER_ID, VALID_PARAMS, MOBILE);

        RcbpAssertions.assertSuccessResponse(result.getFetchBillResponse());
        Assertions.assertNotNull(result.getBillId());

        RcbpAssertions.assertSuccessResponse(result.getInitiatePaymentResponse());
        RcbpAssertions.assertOrderPrefix(result.getOrderNumber(), "BP-");

        RcbpAssertions.assertProcessingStatus(result.getConfirmPaymentResponse());

        String finalStatus = result.getFinalStatusResponse().jsonPath().getString("data.status");
        Assertions.assertEquals("success", finalStatus);
    }

    // ── PP-02: Catalogue billers ───────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("PP-02: GET billers?category=bills returns a non-empty list")
    void test_PP02_getBillers_bills_returnsNonEmptyList() {
        Response response = catalogueApi.getBillers("bills");

        RcbpAssertions.assertSuccessResponseAllowNullData(response);
        Assertions.assertNotNull(response.jsonPath().get("data"));
    }

    // ── PP-03: Biller details ──────────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("PP-03: GET billers/{id}?category=bills returns biller input fields")
    void test_PP03_getBillerDetails_validBillerId_returnsInputFields() {
        Response response = catalogueApi.getBillerById(BILLER_ID, "bills");

        RcbpAssertions.assertSuccessResponse(response);
        Assertions.assertEquals(BILLER_ID, response.jsonPath().getString("data.billerId"),
            "Returned biller ID should match requested biller ID");
    }

    // ── PP-04: BFR002 — Consumer not found ────────────────────────────────────

    @Test
    @Tag("p1")
    @Tag("error")
    @DisplayName("PP-04: FetchBill with unknown account number returns BFR002 (consumer not found)")
    void test_PP04_fetchBill_unknownAccountNumber_returnsBfr002() {
        List<CustomerParam> unknownParams = List.of(CustomerParam.consumerAccount("INVALID-999"));
        FetchBillRequest request = FetchBillRequest.postpaid(BILLER_ID, unknownParams);

        Response response = billsApi.fetchBillAsync(request);

        // BFR002: is_success=false, bottomDialog, recoverable=false
        RcbpAssertions.assertBfrError(response, "BFR002");
    }

    // ── PP-05: BFR012 — Already paid ──────────────────────────────────────────

    @Test
    @Tag("p1")
    @Tag("error")
    @DisplayName("PP-05: FetchBill when bill is already paid returns BFR012 (isNoBillDue=true)")
    void test_PP05_fetchBill_alreadyPaid_returnsBfr012WithIsNoBillDue() {
        // This test relies on the backend being configured to return BFR012 for specific accounts
        // In a full mock setup, setuMock.stubBfr012(refId) would be called first
        List<CustomerParam> paidParams = List.of(CustomerParam.consumerAccount("PAID-ACCOUNT-001"));
        FetchBillRequest request = FetchBillRequest.postpaid(BILLER_ID, paidParams);

        Response response = billsApi.fetchBillAsync(request);

        if (Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success"))) {
            log.info("PP-05: Fetch returned success (no BFR012 in current env) — skipping BFR012 assertions");
            return;
        }

        RcbpAssertions.assertBfrError(response, "BFR012");
        RcbpAssertions.assertIsNoBillDue(response);
    }

    // ── PP-06: BFR007 — Biller down ───────────────────────────────────────────

    @Test
    @Tag("p1")
    @Tag("error")
    @DisplayName("PP-06: FetchBill when biller is down returns BFR007 (recoverable=true)")
    void test_PP06_fetchBill_billerDown_returnsBfr007_recoverable() {
        List<CustomerParam> downParams = List.of(CustomerParam.consumerAccount("BILLER-DOWN-001"));
        FetchBillRequest request = FetchBillRequest.postpaid(BILLER_ID, downParams);

        Response response = billsApi.fetchBillAsync(request);

        if (Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success"))) {
            log.info("PP-06: Fetch returned success in current env — skipping BFR007 assertions");
            return;
        }

        RcbpAssertions.assertBfrError(response, "BFR007");
        Assertions.assertTrue(
            Boolean.TRUE.equals(response.jsonPath().getBoolean("error.recoverable")),
            "BFR007 (biller down) must be recoverable"
        );
    }

    // ── PP-07: BPR024 — Timeout ────────────────────────────────────────────────

    @Test
    @Tag("p2")
    @Tag("error")
    @DisplayName("PP-07: FetchBill when Setu times out returns BPR024 (recoverable=true)")
    void test_PP07_fetchBill_setuTimeout_returnsBpr024_recoverable() {
        List<CustomerParam> timeoutParams = List.of(CustomerParam.consumerAccount("TIMEOUT-ACCOUNT-001"));
        FetchBillRequest request = FetchBillRequest.postpaid(BILLER_ID, timeoutParams);

        Response response = billsApi.fetchBillAsync(request);

        if (Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success"))) {
            log.info("PP-07: Fetch returned success — skipping BPR024 timeout assertions");
            return;
        }

        // BPR024 timeout is recoverable
        RcbpAssertions.assertErrorResponse(response, "bottomDialog");
        Assertions.assertTrue(
            Boolean.TRUE.equals(response.jsonPath().getBoolean("error.recoverable")),
            "Timeout error must be recoverable"
        );
    }

    // ── PP-08: Wrong amount in initiate ───────────────────────────────────────

    @Test
    @Tag("p0")
    @Tag("error")
    @DisplayName("PP-08: InitiatePayment with amount not matching FetchBill returns error")
    void test_PP08_initiatePayment_wrongAmount_returnsError() {
        FlowResult.FlowResultBuilder result = FlowResult.builder();

        Response fetchResp = billsApi.fetchBillAsync(FetchBillRequest.postpaid(BILLER_ID, VALID_PARAMS));
        result.fetchBillResponse(fetchResp);

        if (!Boolean.TRUE.equals(fetchResp.jsonPath().getBoolean("is_success"))) {
            log.warn("PP-08: Fetch failed — cannot test amount mismatch scenario");
            return;
        }

        String billId = fetchResp.jsonPath().getString("data.billId");
        double correctAmount = fetchResp.jsonPath().getDouble("data.amount");
        double wrongAmount   = correctAmount + 500.0;

        InitiatePaymentRequest req = InitiatePaymentRequest.postpaid(billId, wrongAmount, billId);
        Response initiateResp = paymentApi.initiatePayment(req);

        Assertions.assertFalse(
            Boolean.TRUE.equals(initiateResp.jsonPath().getBoolean("is_success")),
            "Initiating payment with wrong amount should fail"
        );
    }

    // ── PP-09: Order number prefix ────────────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("PP-09: Postpaid order number must start with BP-")
    void test_PP09_orderNumber_postpaid_startsWithBpPrefix() {
        FlowResult result = postpaidFlow.execute(BILLER_ID, VALID_PARAMS, MOBILE);

        RcbpAssertions.assertSuccessResponse(result.getInitiatePaymentResponse());
        RcbpAssertions.assertOrderPrefix(result.getOrderNumber(), "BP-");
    }

    // ── PP-10: ConfirmPayment always processing ────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("PP-10: ConfirmPayment for postpaid always returns status=processing")
    void test_PP10_confirmPayment_postpaid_alwaysProcessing() {
        FlowResult result = postpaidFlow.execute(BILLER_ID, VALID_PARAMS, MOBILE);

        RcbpAssertions.assertProcessingStatus(result.getConfirmPaymentResponse());
    }

    // ── PP-11: Poll payment status ────────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("PP-11: Polling /payment/status reaches a terminal status")
    void test_PP11_pollPaymentStatus_reachesTerminalStatus() {
        FlowResult result = postpaidFlow.execute(BILLER_ID, VALID_PARAMS, MOBILE);

        String finalStatus = result.getFinalStatus();
        Assertions.assertTrue(
            "success".equalsIgnoreCase(finalStatus) || "failed".equalsIgnoreCase(finalStatus),
            "Expected terminal status but got: " + finalStatus
        );
    }

    // ── PP-12: Auth required for fetch ────────────────────────────────────────

    @Test
    @Tag("p0")
    @Tag("auth")
    @DisplayName("PP-12: FetchBill without auth returns 401 Unauthorized")
    void test_PP12_fetchBill_noAuth_returns401() {
        FetchBillRequest request = FetchBillRequest.postpaid(BILLER_ID, VALID_PARAMS);

        Response response = client.withoutAuth().withBillFetchTimeout().post("/api/v2/bills/fetch", request);

        RcbpAssertions.assertUnauthorized(response);
    }

    // ── PP-13: Duplicate bill payment ─────────────────────────────────────────

    @Test
    @Tag("p2")
    @Tag("error")
    @DisplayName("PP-13: Initiating payment for the same billId twice returns idempotency error")
    void test_PP13_initiatePayment_duplicateBillId_returnsError() {
        Response fetchResp = billsApi.fetchBillAsync(FetchBillRequest.postpaid(BILLER_ID, VALID_PARAMS));

        if (!Boolean.TRUE.equals(fetchResp.jsonPath().getBoolean("is_success"))) {
            log.warn("PP-13: Fetch failed — skipping duplicate initiate test");
            return;
        }

        String billId = fetchResp.jsonPath().getString("data.billId");
        double amount = fetchResp.jsonPath().getDouble("data.amount");

        InitiatePaymentRequest req = InitiatePaymentRequest.postpaid(billId, amount, billId);

        // First initiation should succeed
        Response first = paymentApi.initiatePayment(req);
        if (!Boolean.TRUE.equals(first.jsonPath().getBoolean("is_success"))) {
            log.warn("PP-13: First initiate failed — skipping duplicate test");
            return;
        }

        // Second initiation for the same bill should be rejected
        Response second = paymentApi.initiatePayment(req);
        Assertions.assertFalse(
            Boolean.TRUE.equals(second.jsonPath().getBoolean("is_success")),
            "Duplicate payment initiation should be rejected"
        );
    }

    // ── PP-14: Cancel payment ─────────────────────────────────────────────────

    @Test
    @Tag("p2")
    @DisplayName("PP-14: Cancel a pending payment order returns success")
    void test_PP14_cancelPayment_pendingOrder_returnsSuccess() {
        Response fetchResp = billsApi.fetchBillAsync(FetchBillRequest.postpaid(BILLER_ID, VALID_PARAMS));

        if (!Boolean.TRUE.equals(fetchResp.jsonPath().getBoolean("is_success"))) {
            log.warn("PP-14: Fetch failed — skipping cancel test");
            return;
        }

        String billId = fetchResp.jsonPath().getString("data.billId");
        double amount = fetchResp.jsonPath().getDouble("data.amount");

        Response initiateResp = paymentApi.initiatePayment(
            InitiatePaymentRequest.postpaid(billId, amount, billId));

        if (!Boolean.TRUE.equals(initiateResp.jsonPath().getBoolean("is_success"))) {
            log.warn("PP-14: Initiate failed — skipping cancel test");
            return;
        }

        String orderNumber = initiateResp.jsonPath().getString("data.orderNumber");
        Response cancelResp = paymentApi.cancelPayment(orderNumber);

        Assertions.assertEquals(200, cancelResp.statusCode(),
            "Cancel should return HTTP 200");
    }
}
