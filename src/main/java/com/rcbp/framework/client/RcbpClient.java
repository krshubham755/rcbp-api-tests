package com.rcbp.framework.client;

import com.rcbp.framework.auth.AuthHelper;
import com.rcbp.framework.config.TestConfig;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.filter.log.RequestLoggingFilter;
import io.restassured.filter.log.ResponseLoggingFilter;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * Central HTTP client for RCBP API interactions.
 *
 * <p>Wraps RestAssured with sensible defaults (base URL, JSON content type, auth header) and
 * exposes a fluent builder API. Separate spec instances are provided for authenticated and
 * unauthenticated requests, and for endpoints requiring a longer read timeout (bill fetch).
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * RcbpClient client = new RcbpClient();
 *
 * // authenticated GET
 * Response r = client.withAuth().get("/api/v2/catalogue/billers", Map.of("category","bills"));
 *
 * // unauthenticated POST (webhooks)
 * Response r = client.withoutAuth().post("/webhook/setu", body);
 *
 * // long-timeout bill fetch
 * Response r = client.withAuth().withBillFetchTimeout().post("/api/v2/bills/fetch", requestBody);
 * }</pre>
 */
public final class RcbpClient {

    private static final Logger log = LoggerFactory.getLogger(RcbpClient.class);

    private final TestConfig config;
    private final AuthHelper authHelper;

    private final RestAssuredConfig defaultConfig;
    private final RestAssuredConfig billFetchConfig;

    public RcbpClient() {
        this.config     = TestConfig.getInstance();
        this.authHelper = new AuthHelper();

        int connectMs = config.getConnectTimeoutSeconds() * 1000;
        int readMs    = config.getReadTimeoutSeconds()    * 1000;
        int billMs    = config.getBillFetchTimeoutSeconds() * 1000;

        this.defaultConfig = RestAssured.config()
            .httpClient(HttpClientConfig.httpClientConfig()
                .setParam("http.connection.timeout", connectMs)
                .setParam("http.socket.timeout", readMs));

        this.billFetchConfig = RestAssured.config()
            .httpClient(HttpClientConfig.httpClientConfig()
                .setParam("http.connection.timeout", connectMs)
                .setParam("http.socket.timeout", billMs));

        log.debug("RcbpClient initialised — baseUrl={}", config.getBaseUrl());
    }

    // ── Builder access ─────────────────────────────────────────────────────────

    /** Returns a request builder pre-configured with the primary JWT auth header. */
    public Builder withAuth() {
        return new Builder(this, authHelper.getBearerHeader(), defaultConfig);
    }

    /** Returns a request builder pre-configured with a given token. */
    public Builder withToken(String token) {
        return new Builder(this, "Bearer " + token, defaultConfig);
    }

    /**
     * Returns a request builder with NO Authorization header.
     * Used for webhook endpoints and auth-failure test scenarios.
     */
    public Builder withoutAuth() {
        return new Builder(this, null, defaultConfig);
    }

    // ── Inner Builder ──────────────────────────────────────────────────────────

    public final class Builder {

        private final RcbpClient parent;
        private final String authHeader;
        private RestAssuredConfig rasConfig;
        private boolean logAll = false;

        private Builder(RcbpClient parent, String authHeader, RestAssuredConfig rasConfig) {
            this.parent     = parent;
            this.authHeader = authHeader;
            this.rasConfig  = rasConfig;
        }

        /**
         * Switch to the longer read-timeout configuration for bill-fetch requests
         * (postpaid / credit-card async polling up to 10 s on the server side).
         */
        public Builder withBillFetchTimeout() {
            this.rasConfig = parent.billFetchConfig;
            return this;
        }

        /** Force request + response logging regardless of outcome. */
        public Builder logAll() {
            this.logAll = true;
            return this;
        }

        // ── HTTP methods ─────────────────────────────────────────────────────

        public Response get(String path) {
            return buildSpec().get(path);
        }

        public Response get(String path, Map<String, ?> queryParams) {
            return buildSpec().queryParams(queryParams).get(path);
        }

        public Response post(String path, Object body) {
            return buildSpec().body(body).post(path);
        }

        public Response post(String path) {
            return buildSpec().post(path);
        }

        public Response put(String path, Object body) {
            return buildSpec().body(body).put(path);
        }

        public Response delete(String path) {
            return buildSpec().delete(path);
        }

        // ── Spec construction ─────────────────────────────────────────────────

        private RequestSpecification buildSpec() {
            RequestSpecBuilder builder = new RequestSpecBuilder()
                .setBaseUri(config.getBaseUrl())
                .setContentType(ContentType.JSON)
                .setConfig(rasConfig)
                .setRelaxedHTTPSValidation();

            if (authHeader != null) {
                builder.addHeader("Authorization", authHeader);
            }

            if (logAll) {
                builder.addFilter(new RequestLoggingFilter());
                builder.addFilter(new ResponseLoggingFilter());
            } else {
                // Log only on failure (status >= 400) — achieved by always logging to a
                // PrintStream that discards if status < 400 is not directly possible with
                // RestAssured filters, so we log on status >= 400 via a custom filter.
                builder.addFilter(new FailureLoggingFilter());
            }

            return RestAssured.given().spec(builder.build());
        }
    }

    // ── Failure logging filter ─────────────────────────────────────────────────

    private static final class FailureLoggingFilter
            implements io.restassured.filter.Filter {

        @Override
        public Response filter(
                io.restassured.specification.FilterableRequestSpecification requestSpec,
                io.restassured.specification.FilterableResponseSpecification responseSpec,
                io.restassured.filter.FilterContext context) {

            Response response = context.next(requestSpec, responseSpec);
            if (response.statusCode() >= 400) {
                log.warn("HTTP {} {} — Response body: {}",
                    response.statusCode(),
                    requestSpec.getURI(),
                    response.body().asString());
            }
            return response;
        }
    }
}
