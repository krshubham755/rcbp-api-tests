package com.rcbp.api;

import com.rcbp.framework.client.RcbpClient;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * API layer for recharge-related endpoints.
 *
 * <ul>
 *   <li>{@code GET /api/v2/recharge/fetch/operators/states}</li>
 *   <li>{@code GET /api/v2/recharge/fetch/operator-circle?phone_number=...}</li>
 *   <li>{@code GET /api/v2/recharge/fetch/plans?phone_number=...&state_id=...&operator_id=...}</li>
 * </ul>
 */
public class RechargeApi {

    private static final Logger log = LoggerFactory.getLogger(RechargeApi.class);

    private static final String BASE = "/api/v2/recharge/fetch";

    private final RcbpClient client;

    public RechargeApi(RcbpClient client) {
        this.client = client;
    }

    /** Fetches all operators and states (used to populate dropdowns). */
    public Response getOperatorsAndStates() {
        log.debug("GET recharge/fetch/operators/states");
        return client.withAuth().get(BASE + "/operators/states");
    }

    /**
     * Detects the operator and circle for a given phone number.
     *
     * @param phoneNumber 10-digit mobile number
     */
    public Response getOperatorCircle(String phoneNumber) {
        log.debug("GET operator-circle — phone={}", phoneNumber);
        return client.withAuth().get(
            BASE + "/operator-circle",
            Map.of("phone_number", phoneNumber)
        );
    }

    /**
     * Fetches available recharge plans for the given operator, state, and phone number.
     *
     * @param phoneNumber 10-digit mobile number
     * @param stateId     state ID from the operators/states response
     * @param operatorId  operator ID from the operators/states response
     */
    public Response getPlans(String phoneNumber, String stateId, String operatorId) {
        log.debug("GET plans — phone={}, stateId={}, operatorId={}", phoneNumber, stateId, operatorId);
        return client.withAuth().get(
            BASE + "/plans",
            Map.of(
                "phone_number", phoneNumber,
                "state_id", stateId,
                "operator_id", operatorId
            )
        );
    }
}
