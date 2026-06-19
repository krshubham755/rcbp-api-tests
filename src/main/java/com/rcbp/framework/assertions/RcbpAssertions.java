package com.rcbp.framework.assertions;

import io.restassured.response.Response;
import org.assertj.core.api.Assertions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fluent, domain-aware assertions for RCBP API responses.
 *
 * <p><strong>Critical rule</strong>: RCBP returns HTTP 200 for most business errors.
 * These methods always verify {@code is_success} in addition to (or instead of) HTTP status.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * RcbpAssertions.assertSuccessResponse(response);
 * RcbpAssertions.assertBfrError(response, "BFR002");
 * RcbpAssertions.assertOrderPrefix(orderNumber, "BP-");
 * }</pre>
 */
public final class RcbpAssertions {

    private static final Logger log = LoggerFactory.getLogger(RcbpAssertions.class);

    private RcbpAssertions() {}

    // ── Success ────────────────────────────────────────────────────────────────

    /**
     * Asserts that the response indicates a successful API call:
     * <ul>
     *   <li>HTTP status is 200</li>
     *   <li>{@code is_success} is {@code true}</li>
     *   <li>{@code data} is not null</li>
     * </ul>
     */
    public static void assertSuccessResponse(Response response) {
        Assertions.assertThat(response.statusCode())
            .as("Expected HTTP 200 but got %d. Body: %s", response.statusCode(), response.body().asString())
            .isEqualTo(200);

        Boolean isSuccess = response.jsonPath().getBoolean("is_success");
        Assertions.assertThat(isSuccess)
            .as("Expected is_success=true but got %s. Body: %s", isSuccess, response.body().asString())
            .isTrue();

        Object data = response.jsonPath().get("data");
        Assertions.assertThat(data)
            .as("Expected non-null 'data' field in success response. Body: %s", response.body().asString())
            .isNotNull();
    }

    /**
     * Asserts that the response has {@code is_success=true} and HTTP 200, but does NOT
     * require a non-null {@code data} field (useful for list responses that can be empty).
     */
    public static void assertSuccessResponseAllowNullData(Response response) {
        Assertions.assertThat(response.statusCode())
            .as("Expected HTTP 200. Body: %s", response.body().asString())
            .isEqualTo(200);

        Assertions.assertThat(response.jsonPath().getBoolean("is_success"))
            .as("Expected is_success=true. Body: %s", response.body().asString())
            .isTrue();
    }

    // ── Error ──────────────────────────────────────────────────────────────────

    /**
     * Asserts a business error response (HTTP 200, is_success=false, non-null error object):
     *
     * @param response    the API response
     * @param displayType expected value of {@code error.display} (e.g., {@code "bottomDialog"})
     */
    public static void assertErrorResponse(Response response, String displayType) {
        Assertions.assertThat(response.statusCode())
            .as("Expected HTTP 200 for business error. Body: %s", response.body().asString())
            .isEqualTo(200);

        Assertions.assertThat(response.jsonPath().getBoolean("is_success"))
            .as("Expected is_success=false for error response. Body: %s", response.body().asString())
            .isFalse();

        String display = response.jsonPath().getString("error.display");
        Assertions.assertThat(display)
            .as("Expected error.display='%s' but got '%s'. Body: %s",
                displayType, display, response.body().asString())
            .isEqualTo(displayType);

        Assertions.assertThat(response.jsonPath().getString("error.title"))
            .as("error.title should not be blank")
            .isNotBlank();
    }

    /**
     * Asserts that the error response corresponds to a specific Setu error code.
     *
     * <p>RCBP translates Setu error codes into user-facing error objects. This method validates
     * the key error object fields that indicate the Setu error was handled correctly.
     *
     * @param response the API response
     * @param setuCode the Setu error code (e.g., {@code "BFR002"}, {@code "BFR012"})
     */
    public static void assertBfrError(Response response, String setuCode) {
        assertErrorResponse(response, "bottomDialog");

        // All Setu BFR errors should have a non-blank subTitle
        Assertions.assertThat(response.jsonPath().getString("error.subTitle"))
            .as("error.subTitle should not be blank for Setu error %s", setuCode)
            .isNotBlank();

        switch (setuCode) {
            case "BFR002" -> {
                // Consumer not found — non-recoverable
                Assertions.assertThat(response.jsonPath().getBoolean("error.recoverable"))
                    .as("BFR002 should be non-recoverable")
                    .isFalse();
            }
            case "BFR012" -> {
                // Already paid — isNoBillDue should be true
                assertIsNoBillDue(response);
            }
            case "BFR007" -> {
                // Biller down — recoverable
                Assertions.assertThat(response.jsonPath().getBoolean("error.recoverable"))
                    .as("BFR007 (biller down) should be recoverable")
                    .isTrue();
            }
            case "BPR024" -> {
                // Timeout — recoverable
                Assertions.assertThat(response.jsonPath().getBoolean("error.recoverable"))
                    .as("BPR024 (timeout) should be recoverable")
                    .isTrue();
            }
            case "BRP008", "BPR001" -> {
                // Payment rejected / duplicate — non-recoverable
                Assertions.assertThat(response.jsonPath().getBoolean("error.recoverable"))
                    .as("%s should be non-recoverable", setuCode)
                    .isFalse();
            }
            default -> log.warn("No specific assertions defined for Setu code '{}' — only generic error checks applied", setuCode);
        }
    }

    // ── Payment confirmation ───────────────────────────────────────────────────

    /**
     * Asserts that a payment confirmation response always returns {@code status=processing}.
     *
     * <p>This is a fundamental RCBP contract: the confirmation endpoint NEVER returns
     * 'success' directly. Callers must poll {@code /api/v2/payment/status}.
     */
    public static void assertProcessingStatus(Response response) {
        assertSuccessResponse(response);

        String status = response.jsonPath().getString("data.status");
        Assertions.assertThat(status)
            .as("ConfirmPayment MUST always return status='processing', got '%s'. Body: %s",
                status, response.body().asString())
            .isEqualToIgnoringCase("processing");
    }

    // ── Order prefix ───────────────────────────────────────────────────────────

    /**
     * Asserts that the given order number starts with the expected prefix.
     *
     * <ul>
     *   <li>Bills / credit card payments: must start with {@code "BP-"}</li>
     *   <li>Recharge (prepaid) payments: must start with {@code "RC-"}</li>
     * </ul>
     */
    public static void assertOrderPrefix(String orderNumber, String expectedPrefix) {
        Assertions.assertThat(orderNumber)
            .as("Order number '%s' should start with '%s'", orderNumber, expectedPrefix)
            .isNotBlank()
            .startsWith(expectedPrefix);
    }

    // ── Bill-specific ──────────────────────────────────────────────────────────

    /**
     * Asserts that {@code error.isNoBillDue=true}, indicating an "already paid" / zero-due
     * scenario (Setu BFR012).
     */
    public static void assertIsNoBillDue(Response response) {
        Assertions.assertThat(response.jsonPath().getBoolean("error.isNoBillDue"))
            .as("Expected error.isNoBillDue=true (BFR012 already-paid). Body: %s", response.body().asString())
            .isTrue();
    }

    // ── Auth ───────────────────────────────────────────────────────────────────

    /**
     * Asserts that the response indicates an authentication failure (HTTP 401).
     */
    public static void assertUnauthorized(Response response) {
        Assertions.assertThat(response.statusCode())
            .as("Expected HTTP 401 Unauthorized. Body: %s", response.body().asString())
            .isEqualTo(401);
    }

    /**
     * Asserts that the response indicates a forbidden operation (HTTP 403).
     */
    public static void assertForbidden(Response response) {
        Assertions.assertThat(response.statusCode())
            .as("Expected HTTP 403 Forbidden. Body: %s", response.body().asString())
            .isEqualTo(403);
    }

    // ── HTTP-level helpers ─────────────────────────────────────────────────────

    /**
     * Asserts HTTP 200 only. Does not inspect body fields.
     * Prefer {@link #assertSuccessResponse(Response)} for most cases.
     */
    public static void assertHttp200(Response response) {
        Assertions.assertThat(response.statusCode())
            .as("Expected HTTP 200. Body: %s", response.body().asString())
            .isEqualTo(200);
    }

    /**
     * Asserts HTTP 400 Bad Request.
     */
    public static void assertBadRequest(Response response) {
        Assertions.assertThat(response.statusCode())
            .as("Expected HTTP 400 Bad Request. Body: %s", response.body().asString())
            .isEqualTo(400);
    }
}
