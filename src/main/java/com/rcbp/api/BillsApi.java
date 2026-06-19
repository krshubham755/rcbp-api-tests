package com.rcbp.api;

import com.rcbp.framework.client.RcbpClient;
import com.rcbp.models.request.FetchBillRequest;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * API layer for bill fetch endpoint.
 *
 * <ul>
 *   <li>{@code POST /api/v2/bills/fetch}</li>
 * </ul>
 *
 * <p><strong>Timeout behaviour</strong>:
 * <ul>
 *   <li>Prepaid: synchronous, typically &lt;1 s</li>
 *   <li>Postpaid / credit-card: async, server polls Setu up to 10 s</li>
 * </ul>
 * Use {@link #fetchBillAsync(FetchBillRequest)} for postpaid/credit-card to use the
 * extended read-timeout configuration.
 */
public class BillsApi {

    private static final Logger log = LoggerFactory.getLogger(BillsApi.class);

    private static final String FETCH_PATH = "/api/v2/bills/fetch";

    private final RcbpClient client;

    public BillsApi(RcbpClient client) {
        this.client = client;
    }

    /**
     * Fetches a bill with the default read timeout. Use for prepaid recharge (fast response).
     */
    public Response fetchBill(FetchBillRequest request) {
        log.debug("POST bills/fetch — billerId={}, category={}", request.getBillerId(), request.getCategory());
        return client.withAuth().post(FETCH_PATH, request);
    }

    /**
     * Fetches a bill with the extended read timeout (15 s). Use for postpaid and credit card,
     * where the server polls Setu asynchronously for up to 10 seconds.
     */
    public Response fetchBillAsync(FetchBillRequest request) {
        log.debug("POST bills/fetch (extended timeout) — billerId={}, category={}", request.getBillerId(), request.getCategory());
        return client.withAuth().withBillFetchTimeout().post(FETCH_PATH, request);
    }
}
