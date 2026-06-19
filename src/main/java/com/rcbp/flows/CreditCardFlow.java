package com.rcbp.flows;

import com.rcbp.api.BillsApi;
import com.rcbp.api.CatalogueApi;
import com.rcbp.api.PaymentApi;
import com.rcbp.framework.client.RcbpClient;
import com.rcbp.framework.polling.PollingHelper;
import com.rcbp.models.request.ConfirmPaymentRequest;
import com.rcbp.models.request.FetchBillRequest;
import com.rcbp.models.request.InitiatePaymentRequest;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Orchestrates the complete credit card bill payment flow.
 *
 * <p>Key differences from postpaid:
 * <ul>
 *   <li>Category is {@code "creditCard"} throughout</li>
 *   <li>Customer param mobile MUST match the JWT user's mobile (validated by server)</li>
 *   <li>{@code exactness=EXACT} is enforced — partial payments are not allowed</li>
 *   <li>{@code isPayMoreAllowed=false} always</li>
 *   <li>Order number starts with {@code "BP-"} (same as bills)</li>
 * </ul>
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * CreditCardFlow flow = new CreditCardFlow(client);
 * FlowResult result = flow.execute("9876543210", "HDFC-CREDIT");
 * assertThat(result.getFinalStatus()).isEqualTo("success");
 * }</pre>
 */
public class CreditCardFlow {

    private static final Logger log = LoggerFactory.getLogger(CreditCardFlow.class);

    private final CatalogueApi catalogueApi;
    private final BillsApi billsApi;
    private final PaymentApi paymentApi;
    private final PollingHelper pollingHelper;

    public CreditCardFlow(RcbpClient client) {
        this.catalogueApi  = new CatalogueApi(client);
        this.billsApi      = new BillsApi(client);
        this.paymentApi    = new PaymentApi(client);
        this.pollingHelper = new PollingHelper();
    }

    /**
     * Executes the full credit card payment flow.
     *
     * @param mobileNumber the user's mobile (MUST match JWT token's mobile claim)
     * @param billerId     the credit card biller ID
     * @return {@link FlowResult} with all intermediate responses
     */
    public FlowResult execute(String mobileNumber, String billerId) {
        FlowResult.FlowResultBuilder result = FlowResult.builder();

        log.info("CreditCardFlow — mobile={}, billerId={}", mobileNumber, billerId);

        // Step 1: GET billers (creditCard)
        Response billers = catalogueApi.getBillers("creditCard");
        result.operatorsStatesResponse(billers);

        // Step 2: GET biller details
        Response billerDetails = catalogueApi.getBillerById(billerId, "creditCard");
        result.billerDetailsResponse(billerDetails);

        // Step 3: POST bills/fetch (async, extended timeout; mobile must match JWT user)
        FetchBillRequest fetchReq = FetchBillRequest.creditCard(billerId, mobileNumber);
        Response fetchResp = billsApi.fetchBillAsync(fetchReq);
        result.fetchBillResponse(fetchResp);

        String billId = fetchResp.jsonPath().getString("data.billId");
        Double amount = fetchResp.jsonPath().getDouble("data.amount");
        result.billId(billId);

        // Step 4: POST payment/initiate (EXACT amount — no partial payments)
        InitiatePaymentRequest initiateReq = InitiatePaymentRequest.creditCard(billId, amount, billId);
        Response initiateResp = paymentApi.initiatePayment(initiateReq);
        result.initiatePaymentResponse(initiateResp);

        String orderNumber = initiateResp.jsonPath().getString("data.orderNumber");
        result.orderNumber(orderNumber);

        // Step 5: POST payment/confirmation
        ConfirmPaymentRequest confirmReq = ConfirmPaymentRequest.upi(
            orderNumber,
            "UPI-REF-" + UUID.randomUUID().toString().substring(0, 8),
            amount,
            mobileNumber
        );
        Response confirmResp = paymentApi.confirmPayment(confirmReq);
        result.confirmPaymentResponse(confirmResp);

        // Step 6: Poll payment/status
        Response statusResp = pollingHelper.pollUntilTerminalStatus(orderNumber, paymentApi);
        result.finalStatusResponse(statusResp);

        String finalStatus = statusResp.jsonPath().getString("data.status");
        result.finalStatus(finalStatus);

        log.info("CreditCardFlow complete — orderNumber={}, finalStatus={}", orderNumber, finalStatus);
        return result.build();
    }

    /**
     * Executes only up to the bill fetch step. Used to test mobile-mismatch errors and
     * Setu error codes without proceeding to payment.
     *
     * @param mobileNumber      the mobile to use in customerParams
     * @param billerId          the credit card biller ID
     */
    public FlowResult executeUntilFetch(String mobileNumber, String billerId) {
        FlowResult.FlowResultBuilder result = FlowResult.builder();

        Response billerDetails = catalogueApi.getBillerById(billerId, "creditCard");
        result.billerDetailsResponse(billerDetails);

        FetchBillRequest fetchReq = FetchBillRequest.creditCard(billerId, mobileNumber);
        Response fetchResp = billsApi.fetchBillAsync(fetchReq);
        result.fetchBillResponse(fetchResp);

        return result.build();
    }
}
