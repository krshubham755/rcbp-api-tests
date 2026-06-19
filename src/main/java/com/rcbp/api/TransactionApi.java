package com.rcbp.api;

import com.rcbp.framework.client.RcbpClient;
import io.restassured.response.Response;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * API layer for transaction and order history endpoints.
 *
 * <ul>
 *   <li>{@code GET /api/v2/transaction/history}</li>
 *   <li>{@code GET /api/v2/transaction/details}</li>
 *   <li>{@code GET /api/v2/order/status}</li>
 * </ul>
 */
public class TransactionApi {

    private static final Logger log = LoggerFactory.getLogger(TransactionApi.class);

    private final RcbpClient client;

    public TransactionApi(RcbpClient client) {
        this.client = client;
    }

    /**
     * Returns paginated transaction history.
     *
     * @param page     1-based page number
     * @param pageSize number of records per page
     * @param from     optional start date (ISO-8601, e.g., {@code "2024-01-01"})
     * @param to       optional end date (ISO-8601, e.g., {@code "2024-12-31"})
     * @param status   optional status filter (e.g., {@code "success"}, {@code "failed"})
     */
    public Response getTransactionHistory(int page, int pageSize, String from, String to, String status) {
        log.debug("GET transaction/history — page={}, pageSize={}, status={}", page, pageSize, status);

        Map<String, Object> params = new HashMap<>();
        params.put("page", page);
        params.put("page_size", pageSize);
        if (StringUtils.isNotBlank(from))   params.put("from", from);
        if (StringUtils.isNotBlank(to))     params.put("to", to);
        if (StringUtils.isNotBlank(status)) params.put("status", status);

        return client.withAuth().get("/api/v2/transaction/history", params);
    }

    /**
     * Returns transaction history with defaults (page 1, 10 records, no filters).
     */
    public Response getTransactionHistory() {
        return getTransactionHistory(1, 10, null, null, null);
    }

    /**
     * Returns detailed information for a specific transaction.
     *
     * @param orderNumber the order number (BP-... or RC-...)
     */
    public Response getTransactionDetails(String orderNumber) {
        log.debug("GET transaction/details — orderNumber={}", orderNumber);
        return client.withAuth().get(
            "/api/v2/transaction/details",
            Map.of("orderNumber", orderNumber)
        );
    }

    /**
     * Returns the current order status (alias for {@code /payment/status} but from the
     * transaction service perspective).
     *
     * @param orderNumber the order number
     */
    public Response getOrderStatus(String orderNumber) {
        log.debug("GET order/status — orderNumber={}", orderNumber);
        return client.withAuth().get(
            "/api/v2/order/status",
            Map.of("orderNumber", orderNumber)
        );
    }
}
