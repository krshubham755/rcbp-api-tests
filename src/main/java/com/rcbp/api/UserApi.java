package com.rcbp.api;

import com.rcbp.framework.client.RcbpClient;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * API layer for user management endpoints.
 *
 * <ul>
 *   <li>{@code GET /api/v2/user/connections}</li>
 *   <li>{@code PUT /api/v2/user/connections}</li>
 *   <li>{@code GET /api/v2/user/recent-bills}</li>
 *   <li>{@code GET /api/v2/user/first-time-user/details}</li>
 * </ul>
 */
public class UserApi {

    private static final Logger log = LoggerFactory.getLogger(UserApi.class);

    private static final String BASE = "/api/v2/user";

    private final RcbpClient client;

    public UserApi(RcbpClient client) {
        this.client = client;
    }

    /**
     * Returns the user's saved biller connections for the given category.
     *
     * @param categoryCode the category code (e.g., {@code "bills"}, {@code "mobileprepaid"})
     */
    public Response getConnections(String categoryCode) {
        log.debug("GET user/connections — categoryCode={}", categoryCode);
        return client.withAuth().get(
            BASE + "/connections",
            Map.of("category_code", categoryCode)
        );
    }

    /**
     * Updates a saved connection (rename or delete).
     *
     * @param connectionId the connection ID to modify
     * @param action       {@code "delete"} or {@code "rename"}
     */
    public Response updateConnection(String connectionId, String action) {
        log.debug("PUT user/connections — connectionId={}, action={}", connectionId, action);
        return client.withAuth().put(
            BASE + "/connections",
            Map.of("connectionId", connectionId, "action", action)
        );
    }

    /**
     * Updates a saved connection with a new nickname.
     *
     * @param connectionId the connection ID
     * @param newNickname  the new nickname
     */
    public Response renameConnection(String connectionId, String newNickname) {
        log.debug("PUT user/connections (rename) — connectionId={}, nickname={}", connectionId, newNickname);
        return client.withAuth().put(
            BASE + "/connections",
            Map.of("connectionId", connectionId, "action", "rename", "nickname", newNickname)
        );
    }

    /**
     * Returns the user's recent bill payments (for display in the home screen).
     */
    public Response getRecentBills() {
        log.debug("GET user/recent-bills");
        return client.withAuth().get(BASE + "/recent-bills");
    }

    /**
     * Returns first-time-user onboarding details.
     */
    public Response getFirstTimeUserDetails() {
        log.debug("GET user/first-time-user/details");
        return client.withAuth().get(BASE + "/first-time-user/details");
    }
}
