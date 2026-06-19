package com.rcbp.flows;

import com.rcbp.api.BillsApi;
import com.rcbp.api.CatalogueApi;
import com.rcbp.api.PaymentApi;
import com.rcbp.framework.client.RcbpClient;
import com.rcbp.framework.polling.PollingHelper;
import com.rcbp.models.request.ConfirmPaymentRequest;
import com.rcbp.models.request.CustomerParam;
import com.rcbp.models.request.FetchBillRequest;
import com.rcbp.models.request.InitiatePaymentRequest;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the complete postpaid bill payment flow:
 *
 * <ol>
 *   <li>GET billers?category=bills → pick biller</li>
 *   <li>GET billers/{billerId}?category=bills → get input fields</li>
 *   <li>POST bills/fetch (extended 15s timeout for async Setu polling) → get billId + amount</li>
 *   <li>POST payment/initiate → orderNumber starts with {@code "BP-"}</li>
 *   <li>POST payment/confirmation → always {@code processing}</li>
 *   <li>GET payment/status (poll) → final status</li>
 * </ol>
 */
public class PostpaidFlow {

    private static final Logger log = LoggerFactory.getLogger(PostpaidFlow.class);

    private final CatalogueApi catalogueApi;
    private final BillsApi billsApi;
    private final PaymentApi paymentApi;
    private final PollingHelper pollingHelper;

    public PostpaidFlow(RcbpClient client) {
        this.catalogueApi  = new CatalogueApi(client);
        this.billsApi      = new BillsApi(client);
        this.paymentApi    = new PaymentApi(client);
        this.pollingHelper = new PollingHelper();
    }

    /**
     * Executes the full postpaid payment flow.
     *
     * @param billerId        the biller ID
     * @param customerParams  list of customer parameters for this biller
     * @param mobileNumber    user's mobile (for payment confirmation)
     * @return {@link FlowResult} with all intermediate responses
     */
    public FlowResult execute(String billerId, List<CustomerParam> customerParams, String mobileNumber) {
        FlowResult.FlowResultBuilder result = FlowResult.builder();

        log.info("PostpaidFlow — billerId={}", billerId);

        // Step 1: GET billers
        Response billers = catalogueApi.getBillers("bills");
        result.operatorsStatesResponse(billers); // re-using existing field

        // Step 2: GET biller details
        Response billerDetails = catalogueApi.getBillerById(billerId, "bills");
        result.billerDetailsResponse(billerDetails);

        // Step 3: POST bills/fetch (async — use extended timeout)
        FetchBillRequest fetchReq = FetchBillRequest.postpaid(billerId, customerParams);
        Response fetchResp = billsApi.fetchBillAsync(fetchReq);
        result.fetchBillResponse(fetchResp);

        String billId = fetchResp.jsonPath().getString("data.billId");
        Double amount = fetchResp.jsonPath().getDouble("data.amount");
        result.billId(billId);

        // Step 4: POST payment/initiate
        InitiatePaymentRequest initiateReq = InitiatePaymentRequest.postpaid(billId, amount, billId);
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

        log.info("PostpaidFlow complete — orderNumber={}, finalStatus={}", orderNumber, finalStatus);
        return result.build();
    }

    /**
     * Executes only the bill fetch step (for error-path testing without initiating payment).
     *
     * @param billerId       the biller ID
     * @param customerParams customer parameters for lookup
     */
    public FlowResult executeUntilFetch(String billerId, List<CustomerParam> customerParams) {
        FlowResult.FlowResultBuilder result = FlowResult.builder();

        Response billerDetails = catalogueApi.getBillerById(billerId, "bills");
        result.billerDetailsResponse(billerDetails);

        FetchBillRequest fetchReq = FetchBillRequest.postpaid(billerId, customerParams);
        Response fetchResp = billsApi.fetchBillAsync(fetchReq);
        result.fetchBillResponse(fetchResp);

        return result.build();
    }
}
