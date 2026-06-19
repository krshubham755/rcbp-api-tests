package com.rcbp.api;

import com.rcbp.framework.client.RcbpClient;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * API layer for catalogue-related endpoints.
 *
 * <ul>
 *   <li>{@code GET /api/v2/catalogue/billers?category=...}</li>
 *   <li>{@code GET /api/v2/catalogue/billers/{billerId}?category=...}</li>
 * </ul>
 */
public class CatalogueApi {

    private static final Logger log = LoggerFactory.getLogger(CatalogueApi.class);

    private static final String BILLERS_PATH = "/api/v2/catalogue/billers";

    private final RcbpClient client;

    public CatalogueApi(RcbpClient client) {
        this.client = client;
    }

    /**
     * Fetches all billers for a given category.
     *
     * @param category one of: {@code "bills"}, {@code "mobileprepaid"}, {@code "creditCard"}, {@code "fastag"}
     */
    public Response getBillers(String category) {
        log.debug("GET billers — category={}", category);
        return client.withAuth().get(BILLERS_PATH, Map.of("category", category));
    }

    /**
     * Fetches a specific biller's details (including its customer input fields).
     *
     * @param billerId the biller ID
     * @param category the biller's category
     */
    public Response getBillerById(String billerId, String category) {
        log.debug("GET biller — billerId={}, category={}", billerId, category);
        return client.withAuth().get(
            BILLERS_PATH + "/" + billerId,
            Map.of("category", category)
        );
    }
}
