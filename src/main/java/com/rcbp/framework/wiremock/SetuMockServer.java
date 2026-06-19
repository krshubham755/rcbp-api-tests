package com.rcbp.framework.wiremock;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.stubbing.StubMapping;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rcbp.framework.config.TestConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

/**
 * Manages a WireMock server that simulates the Setu BBPS gateway.
 *
 * <p>This server intercepts outbound calls from the RCBP service to Setu, allowing tests
 * to exercise error paths (BFR002, BFR007, BFR012, BPR024) without a live Setu connection.
 *
 * <p><strong>Stateful bill fetch</strong>: Setu's bill-fetch is a two-step async flow:
 * <ol>
 *   <li>POST {@code /api/v1/bills/fetch-request} → returns a {@code refId}</li>
 *   <li>GET  {@code /api/v1/bills/{refId}} → returns the bill result</li>
 * </ol>
 * The stubs are configured to match on the same {@code refId} used by RCBP.
 *
 * <h3>Lifecycle</h3>
 * <pre>{@code
 * SetuMockServer setu = new SetuMockServer();
 * setu.start();
 *
 * setu.stubBillFetchSuccess("ref-abc");
 * // ... run test ...
 *
 * setu.stop();
 * }</pre>
 */
public final class SetuMockServer {

    private static final Logger log = LoggerFactory.getLogger(SetuMockServer.class);

    private static final String STUBS_RESOURCE_BASE = "stubs/";

    private final WireMockServer server;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SetuMockServer() {
        int port = TestConfig.getInstance().getSetuMockPort();
        this.server = new WireMockServer(
            WireMockConfiguration.wireMockConfig()
                .port(port)
                .usingFilesUnderClasspath(".")
        );
        log.info("SetuMockServer configured on port {}", port);
    }

    public SetuMockServer(int port) {
        this.server = new WireMockServer(
            WireMockConfiguration.wireMockConfig().port(port)
        );
        log.info("SetuMockServer configured on port {}", port);
    }

    // ── Lifecycle ──────────────────────────────────────────────────────────────

    public void start() {
        if (!server.isRunning()) {
            server.start();
            WireMock.configureFor("localhost", server.port());
            log.info("SetuMockServer started on port {}", server.port());
        }
    }

    public void stop() {
        if (server.isRunning()) {
            server.stop();
            log.info("SetuMockServer stopped");
        }
    }

    public void reset() {
        server.resetAll();
        log.debug("SetuMockServer stubs reset");
    }

    public int getPort() {
        return server.port();
    }

    public boolean isRunning() {
        return server.isRunning();
    }

    // ── Stub loaders ───────────────────────────────────────────────────────────

    /**
     * Loads and registers a WireMock stub from a JSON file in {@code src/test/resources/stubs/}.
     *
     * @param stubFileName file name (e.g., {@code "setu_bill_fetch_success.json"})
     */
    public void loadStub(String stubFileName) {
        String resourcePath = STUBS_RESOURCE_BASE + stubFileName;
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new IllegalArgumentException("Stub resource not found: " + resourcePath);
            }
            String stubJson = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            StubMapping stub = StubMapping.buildFrom(stubJson);
            server.addStubMapping(stub);
            log.debug("Loaded WireMock stub from {}", resourcePath);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load stub: " + resourcePath, e);
        }
    }

    // ── Pre-built stubs ────────────────────────────────────────────────────────

    /**
     * Stubs a successful two-step bill fetch:
     * <ol>
     *   <li>POST /api/v1/bills/fetch-request → 200, body contains {@code refId}</li>
     *   <li>GET  /api/v1/bills/{refId} → 200, PAYMENT_DUE with ₹1250</li>
     * </ol>
     *
     * @param refId the reference ID to use in both the response body and the GET URL match
     */
    public void stubBillFetchSuccess(String refId) {
        stubBillFetchSuccess(refId, "1250.00", "Test User");
    }

    public void stubBillFetchSuccess(String refId, String amount, String customerName) {
        // Step 1: POST fetch-request → returns refId
        server.stubFor(
            WireMock.post(WireMock.urlPathEqualTo("/api/v1/bills/fetch-request"))
                .willReturn(WireMock.aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody(buildFetchRequestResponse(refId)))
        );

        // Step 2: GET /api/v1/bills/{refId} → PAYMENT_DUE
        server.stubFor(
            WireMock.get(WireMock.urlPathEqualTo("/api/v1/bills/" + refId))
                .willReturn(WireMock.aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody(buildBillFetchSuccessBody(refId, amount, customerName)))
        );

        log.debug("Stubbed bill-fetch success: refId={}, amount={}", refId, amount);
    }

    /**
     * Stubs Setu to return BFR002 (Consumer not found) for GET /api/v1/bills/{refId}.
     */
    public void stubBfr002(String refId) {
        stubFetchRequestStep(refId);
        server.stubFor(
            WireMock.get(WireMock.urlPathEqualTo("/api/v1/bills/" + refId))
                .willReturn(WireMock.aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody(buildBfrErrorBody(refId, "BFR002", "Consumer not found")))
        );
        log.debug("Stubbed BFR002 for refId={}", refId);
    }

    /**
     * Stubs Setu to return BFR012 (Already paid / no bill due) for GET /api/v1/bills/{refId}.
     */
    public void stubBfr012(String refId) {
        stubFetchRequestStep(refId);
        server.stubFor(
            WireMock.get(WireMock.urlPathEqualTo("/api/v1/bills/" + refId))
                .willReturn(WireMock.aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody(buildBfrErrorBody(refId, "BFR012", "No bill due")))
        );
        log.debug("Stubbed BFR012 for refId={}", refId);
    }

    /**
     * Stubs Setu to return BFR007 (Biller down) for GET /api/v1/bills/{refId}.
     */
    public void stubBfr007(String refId) {
        stubFetchRequestStep(refId);
        server.stubFor(
            WireMock.get(WireMock.urlPathEqualTo("/api/v1/bills/" + refId))
                .willReturn(WireMock.aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody(buildBfrErrorBody(refId, "BFR007", "Biller technical error")))
        );
        log.debug("Stubbed BFR007 for refId={}", refId);
    }

    /**
     * Stubs Setu to time out (delay 11 seconds) for GET /api/v1/bills/{refId}.
     * This triggers a BPR024 timeout in RCBP.
     */
    public void stubBpr024Timeout(String refId) {
        stubFetchRequestStep(refId);
        server.stubFor(
            WireMock.get(WireMock.urlPathEqualTo("/api/v1/bills/" + refId))
                .willReturn(WireMock.aResponse()
                    .withStatus(200)
                    .withFixedDelay(11_000) // 11 seconds — exceeds RCBP's 10s Setu timeout
                    .withHeader("Content-Type", "application/json")
                    .withBody(buildBfrErrorBody(refId, "BPR024", "Transaction timed out")))
        );
        log.debug("Stubbed BPR024 timeout for refId={}", refId);
    }

    /**
     * Stubs a successful prepaid recharge:
     * POST /api/v1/prepaid/recharge → 200, status=SUCCESS
     */
    public void stubPrepaidSuccess(String refId) {
        server.stubFor(
            WireMock.post(WireMock.urlPathEqualTo("/api/v1/prepaid/recharge"))
                .willReturn(WireMock.aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody(buildPrepaidSuccessBody(refId)))
        );
        log.debug("Stubbed prepaid success for refId={}", refId);
    }

    // ── Body builders ──────────────────────────────────────────────────────────

    private String buildFetchRequestResponse(String refId) {
        return """
            {
              "status": 200,
              "success": true,
              "data": {
                "refId": "%s",
                "status": "INITIATED"
              }
            }
            """.formatted(refId);
    }

    private String buildBillFetchSuccessBody(String refId, String amount, String customerName) {
        return """
            {
              "status": 200,
              "success": true,
              "data": {
                "refId": "%s",
                "status": "PAYMENT_DUE",
                "amount": %s,
                "dueDate": "2024-12-31",
                "customerName": "%s",
                "billerRefNum": "BRN-%s",
                "additionalInfo": {
                  "billDate": "2024-12-01",
                  "billNumber": "BILL-001"
                }
              }
            }
            """.formatted(refId, amount, customerName, refId.substring(0, Math.min(refId.length(), 8)));
    }

    private String buildBfrErrorBody(String refId, String errorCode, String errorMessage) {
        return """
            {
              "status": 200,
              "success": false,
              "data": {
                "refId": "%s",
                "status": "FAILED"
              },
              "error": {
                "code": "%s",
                "message": "%s"
              }
            }
            """.formatted(refId, errorCode, errorMessage);
    }

    private String buildPrepaidSuccessBody(String refId) {
        return """
            {
              "status": 200,
              "success": true,
              "data": {
                "refId": "%s",
                "status": "SUCCESS",
                "operatorRefId": "OP-%s"
              }
            }
            """.formatted(refId, UUID.randomUUID().toString().substring(0, 8));
    }

    /** Registers the POST fetch-request stub (step 1) without setting up step 2. */
    private void stubFetchRequestStep(String refId) {
        server.stubFor(
            WireMock.post(WireMock.urlPathEqualTo("/api/v1/bills/fetch-request"))
                .willReturn(WireMock.aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody(buildFetchRequestResponse(refId)))
        );
    }
}
