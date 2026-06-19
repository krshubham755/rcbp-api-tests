package com.rcbp.flows;

import com.rcbp.api.BillsApi;
import com.rcbp.api.PaymentApi;
import com.rcbp.api.RechargeApi;
import com.rcbp.framework.client.RcbpClient;
import com.rcbp.framework.config.TestConfig;
import com.rcbp.framework.polling.PollingHelper;
import com.rcbp.models.request.ConfirmPaymentRequest;
import com.rcbp.models.request.FetchBillRequest;
import com.rcbp.models.request.InitiatePaymentRequest;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Orchestrates the complete prepaid mobile recharge flow:
 *
 * <ol>
 *   <li>GET operators/states</li>
 *   <li>GET operator-circle for phone</li>
 *   <li>GET plans</li>
 *   <li>POST bills/fetch (mobileprepaid, fast)</li>
 *   <li>POST payment/initiate → orderNumber must start with {@code "RC-"}</li>
 *   <li>POST payment/confirmation → always returns {@code processing}</li>
 *   <li>GET payment/status (poll) → final {@code success} or {@code failed}</li>
 * </ol>
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * PrepaidFlow flow = new PrepaidFlow(client);
 * FlowResult result = flow.execute("9876543210", billerId, planId, 299.0);
 * assertThat(result.getFinalStatus()).isEqualTo("success");
 * }</pre>
 */
public class PrepaidFlow {

    private static final Logger log = LoggerFactory.getLogger(PrepaidFlow.class);

    private final RechargeApi rechargeApi;
    private final BillsApi billsApi;
    private final PaymentApi paymentApi;
    private final PollingHelper pollingHelper;
    private final TestConfig config;

    public PrepaidFlow(RcbpClient client) {
        this.rechargeApi  = new RechargeApi(client);
        this.billsApi     = new BillsApi(client);
        this.paymentApi   = new PaymentApi(client);
        this.pollingHelper = new PollingHelper();
        this.config       = TestConfig.getInstance();
    }

    /**
     * Executes the full prepaid flow.
     *
     * @param mobileNumber the mobile number to recharge
     * @param billerId     the biller ID for the operator
     * @param planId       the selected plan ID
     * @param amount       the plan amount
     * @return {@link FlowResult} with all intermediate responses
     */
    public FlowResult execute(String mobileNumber, String billerId, String planId, double amount) {
        FlowResult.FlowResultBuilder result = FlowResult.builder();

        log.info("PrepaidFlow — mobile={}, billerId={}, planId={}, amount={}", mobileNumber, billerId, planId, amount);

        // Step 1: GET operators/states
        Response opsStates = rechargeApi.getOperatorsAndStates();
        result.operatorsStatesResponse(opsStates);

        // Step 2: GET operator-circle
        Response opCircle = rechargeApi.getOperatorCircle(mobileNumber);
        result.operatorCircleResponse(opCircle);

        // Step 3: GET plans (using default stateId/operatorId from circle response if available)
        String stateId    = opCircle.jsonPath().getString("data.stateId");
        String operatorId = opCircle.jsonPath().getString("data.operatorId");
        if (stateId == null)    stateId    = "1";
        if (operatorId == null) operatorId = "1";

        Response plans = rechargeApi.getPlans(mobileNumber, stateId, operatorId);
        result.plansResponse(plans);

        // Step 4: POST bills/fetch
        FetchBillRequest fetchReq = FetchBillRequest.prepaid(billerId, planId, mobileNumber);
        Response fetchResp = billsApi.fetchBill(fetchReq);
        result.fetchBillResponse(fetchResp);

        String billId = fetchResp.jsonPath().getString("data.billId");
        result.billId(billId);

        // Step 5: POST payment/initiate
        InitiatePaymentRequest initiateReq = InitiatePaymentRequest.prepaid(billId, amount, planId);
        Response initiateResp = paymentApi.initiatePayment(initiateReq);
        result.initiatePaymentResponse(initiateResp);

        String orderNumber = initiateResp.jsonPath().getString("data.orderNumber");
        result.orderNumber(orderNumber);

        // Step 6: POST payment/confirmation
        ConfirmPaymentRequest confirmReq = ConfirmPaymentRequest.upi(
            orderNumber,
            "UPI-REF-" + UUID.randomUUID().toString().substring(0, 8),
            amount,
            mobileNumber
        );
        Response confirmResp = paymentApi.confirmPayment(confirmReq);
        result.confirmPaymentResponse(confirmResp);

        // Step 7: Poll payment/status
        Response statusResp = pollingHelper.pollUntilTerminalStatus(orderNumber, paymentApi);
        result.finalStatusResponse(statusResp);

        String finalStatus = statusResp.jsonPath().getString("data.status");
        result.finalStatus(finalStatus);

        log.info("PrepaidFlow complete — orderNumber={}, finalStatus={}", orderNumber, finalStatus);
        return result.build();
    }

    /**
     * Executes the flow up to and including bill fetch. Useful for testing fetch-only scenarios
     * (e.g., error codes from Setu during fetch).
     */
    public FlowResult executeUntilFetch(String mobileNumber, String billerId, String planId) {
        FlowResult.FlowResultBuilder result = FlowResult.builder();

        Response opsStates = rechargeApi.getOperatorsAndStates();
        result.operatorsStatesResponse(opsStates);

        Response opCircle = rechargeApi.getOperatorCircle(mobileNumber);
        result.operatorCircleResponse(opCircle);

        FetchBillRequest fetchReq = FetchBillRequest.prepaid(billerId, planId, mobileNumber);
        Response fetchResp = billsApi.fetchBill(fetchReq);
        result.fetchBillResponse(fetchResp);

        return result.build();
    }
}
