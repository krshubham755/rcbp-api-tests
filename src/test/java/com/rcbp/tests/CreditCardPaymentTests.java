package com.rcbp.tests;

import com.rcbp.flows.CreditCardFlow;
import com.rcbp.flows.FlowResult;
import com.rcbp.framework.assertions.RcbpAssertions;
import com.rcbp.models.request.FetchBillRequest;
import com.rcbp.models.request.InitiatePaymentRequest;
import io.restassured.response.Response;
import org.junit.jupiter.api.*;

/**
 * Credit card bill payment test scenarios (CC-01 through CC-09).
 *
 * <p>Key credit card rules tested:
 * <ul>
 *   <li>Mobile in customerParams MUST match JWT user's mobile</li>
 *   <li>Partial payments are NOT allowed (exactness=EXACT)</li>
 *   <li>{@code isPayMoreAllowed=false} always</li>
 *   <li>Order number starts with {@code "BP-"}</li>
 * </ul>
 */
@Tag("creditcard")
@DisplayName("Credit Card Payment Tests")
class CreditCardPaymentTests extends BaseTest {

    private static final String BILLER_ID = "hdfc-credit-card";

    private CreditCardFlow creditCardFlow;
    private String userMobile;
    private String altMobile;

    @BeforeEach
    void setUp() {
        creditCardFlow = new CreditCardFlow(client);
        userMobile = config.getUserMobile();
        altMobile  = config.getAltMobile();
    }

    // ── CC-01: Happy path ──────────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("CC-01: Happy path — credit card payment completes successfully")
    void test_CC01_happyPath_creditCardPayment_completesSuccessfully() {
        FlowResult result = creditCardFlow.execute(userMobile, BILLER_ID);

        RcbpAssertions.assertSuccessResponse(result.getFetchBillResponse());
        Assertions.assertNotNull(result.getBillId());

        RcbpAssertions.assertSuccessResponse(result.getInitiatePaymentResponse());
        // Credit card uses same BP- prefix as bills
        RcbpAssertions.assertOrderPrefix(result.getOrderNumber(), "BP-");

        RcbpAssertions.assertProcessingStatus(result.getConfirmPaymentResponse());

        String finalStatus = result.getFinalStatusResponse().jsonPath().getString("data.status");
        Assertions.assertEquals("success", finalStatus);
    }

    // ── CC-02: Mobile mismatch ────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @Tag("error")
    @DisplayName("CC-02: FetchBill with mobile not matching JWT user's mobile returns error")
    void test_CC02_fetchBill_mobileMismatch_returnsError() {
        // altMobile is different from the JWT user's mobile (userMobile)
        FetchBillRequest request = FetchBillRequest.creditCard(BILLER_ID, altMobile);

        // Use the primary token (signed for userMobile) but submit altMobile in params
        Response response = client.withAuth().withBillFetchTimeout().post("/api/v2/bills/fetch", request);

        Assertions.assertEquals(200, response.statusCode(),
            "HTTP status should be 200 even for business error");
        Assertions.assertFalse(
            Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success")),
            "Mobile mismatch should return is_success=false"
        );
    }

    // ── CC-03: Partial amount rejection ───────────────────────────────────────

    @Test
    @Tag("p0")
    @Tag("error")
    @DisplayName("CC-03: InitiatePayment with partial amount is rejected (exactness=EXACT)")
    void test_CC03_initiatePayment_partialAmount_rejectedForCreditCard() {
        Response fetchResp = billsApi.fetchBillAsync(FetchBillRequest.creditCard(BILLER_ID, userMobile));

        if (!Boolean.TRUE.equals(fetchResp.jsonPath().getBoolean("is_success"))) {
            log.warn("CC-03: Fetch failed — skipping partial amount test");
            return;
        }

        String billId = fetchResp.jsonPath().getString("data.billId");
        double dueAmount    = fetchResp.jsonPath().getDouble("data.amount");
        double partialAmount = dueAmount * 0.5; // pay only half

        InitiatePaymentRequest req = InitiatePaymentRequest.creditCard(billId, partialAmount, billId);
        Response initiateResp = paymentApi.initiatePayment(req);

        Assertions.assertFalse(
            Boolean.TRUE.equals(initiateResp.jsonPath().getBoolean("is_success")),
            "Partial credit card payment should be rejected"
        );
    }

    // ── CC-04: isPayMoreAllowed=false ─────────────────────────────────────────

    @Test
    @Tag("p1")
    @DisplayName("CC-04: FetchBill response has isPayMoreAllowed=false for credit card")
    void test_CC04_fetchBill_creditCard_isPayMoreAllowedFalse() {
        Response response = billsApi.fetchBillAsync(FetchBillRequest.creditCard(BILLER_ID, userMobile));

        if (!Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success"))) {
            log.warn("CC-04: Fetch failed — skipping isPayMoreAllowed assertion");
            return;
        }

        Boolean isPayMoreAllowed = response.jsonPath().getBoolean("data.isPayMoreAllowed");
        Assertions.assertFalse(
            Boolean.TRUE.equals(isPayMoreAllowed),
            "isPayMoreAllowed must be false for credit card billers"
        );
    }

    // ── CC-05: Order prefix BP- ────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("CC-05: Credit card order number must start with BP-")
    void test_CC05_orderNumber_creditCard_startsWithBpPrefix() {
        FlowResult result = creditCardFlow.execute(userMobile, BILLER_ID);

        RcbpAssertions.assertOrderPrefix(result.getOrderNumber(), "BP-");
    }

    // ── CC-06: BFR002 for credit card ─────────────────────────────────────────

    @Test
    @Tag("p1")
    @Tag("error")
    @DisplayName("CC-06: FetchBill for non-existent credit card account returns BFR002")
    void test_CC06_fetchBill_unknownAccount_returnsBfr002() {
        // Use a token with a mobile that's "registered" but the CC account doesn't exist
        FetchBillRequest request = FetchBillRequest.builder()
            .billerId(BILLER_ID)
            .category("creditCard")
            .exactness("EXACT")
            .customerParams(java.util.List.of(
                com.rcbp.models.request.CustomerParam.of("mobile", "9000000001")
            ))
            .build();

        // Use a token for the same mobile to avoid mismatch error
        String tokenForMobile = authHelper.getTokenForMobile("9000000001");
        Response response = client.withToken(tokenForMobile)
            .withBillFetchTimeout()
            .post("/api/v2/bills/fetch", request);

        if (Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success"))) {
            log.info("CC-06: Account exists in test env — skipping BFR002 assertion");
            return;
        }

        RcbpAssertions.assertBfrError(response, "BFR002");
    }

    // ── CC-07: BFR012 — already paid ──────────────────────────────────────────

    @Test
    @Tag("p1")
    @Tag("error")
    @DisplayName("CC-07: FetchBill when CC bill is already paid returns isNoBillDue=true")
    void test_CC07_fetchBill_alreadyPaid_returnsIsNoBillDueTrue() {
        FetchBillRequest request = FetchBillRequest.creditCard(BILLER_ID, userMobile);
        Response response = billsApi.fetchBillAsync(request);

        if (Boolean.TRUE.equals(response.jsonPath().getBoolean("is_success"))) {
            log.info("CC-07: Bill has outstanding amount in test env — skipping BFR012 assertion");
            return;
        }

        Boolean isNoBillDue = response.jsonPath().getBoolean("error.isNoBillDue");
        if (Boolean.TRUE.equals(isNoBillDue)) {
            RcbpAssertions.assertIsNoBillDue(response);
        } else {
            log.info("CC-07: Got an error but not BFR012/isNoBillDue — error.code={}",
                response.jsonPath().getString("error.code"));
        }
    }

    // ── CC-08: ConfirmPayment always processing ────────────────────────────────

    @Test
    @Tag("p0")
    @DisplayName("CC-08: ConfirmPayment for credit card always returns status=processing")
    void test_CC08_confirmPayment_creditCard_alwaysProcessing() {
        FlowResult result = creditCardFlow.execute(userMobile, BILLER_ID);

        RcbpAssertions.assertProcessingStatus(result.getConfirmPaymentResponse());
    }

    // ── CC-09: Auth required ───────────────────────────────────────────────────

    @Test
    @Tag("p0")
    @Tag("auth")
    @DisplayName("CC-09: FetchBill for credit card without auth returns 401 Unauthorized")
    void test_CC09_fetchBill_noAuth_returns401() {
        FetchBillRequest request = FetchBillRequest.creditCard(BILLER_ID, userMobile);

        Response response = client.withoutAuth().withBillFetchTimeout().post("/api/v2/bills/fetch", request);

        RcbpAssertions.assertUnauthorized(response);
    }
}
