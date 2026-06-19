package com.rcbp.tests;

import com.rcbp.api.*;
import com.rcbp.framework.auth.AuthHelper;
import com.rcbp.framework.client.RcbpClient;
import com.rcbp.framework.config.TestConfig;
import com.rcbp.framework.polling.PollingHelper;
import com.rcbp.framework.wiremock.SetuMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Base class for all RCBP API tests.
 *
 * <p>Provides:
 * <ul>
 *   <li>Shared {@link RcbpClient}, API layer instances, and {@link PollingHelper}</li>
 *   <li>Optional {@link SetuMockServer} lifecycle (subclasses override {@link #useMockSetu()} to enable)</li>
 *   <li>Logging setup per test</li>
 * </ul>
 *
 * <h3>Subclass contract</h3>
 * <pre>{@code
 * class MyTests extends BaseTest {
 *
 *     @Test
 *     void test_something() {
 *         Response r = billsApi.fetchBill(request);
 *         RcbpAssertions.assertSuccessResponse(r);
 *     }
 * }
 * }</pre>
 */
public abstract class BaseTest {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    protected TestConfig config;
    protected RcbpClient client;
    protected AuthHelper authHelper;
    protected PollingHelper pollingHelper;

    // API layer
    protected CatalogueApi catalogueApi;
    protected BillsApi     billsApi;
    protected RechargeApi  rechargeApi;
    protected PaymentApi   paymentApi;
    protected UserApi      userApi;
    protected TransactionApi transactionApi;

    // WireMock (only active when useMockSetu() returns true)
    protected SetuMockServer setuMock;

    @BeforeEach
    void setUpBase() {
        config        = TestConfig.getInstance();
        client        = new RcbpClient();
        authHelper    = new AuthHelper();
        pollingHelper = new PollingHelper();

        catalogueApi    = new CatalogueApi(client);
        billsApi        = new BillsApi(client);
        rechargeApi     = new RechargeApi(client);
        paymentApi      = new PaymentApi(client);
        userApi         = new UserApi(client);
        transactionApi  = new TransactionApi(client);

        if (useMockSetu()) {
            setuMock = new SetuMockServer();
            setuMock.start();
            log.info("SetuMockServer started on port {}", setuMock.getPort());
        }

        log.info("=== Test setup complete: {} ===", getClass().getSimpleName());
    }

    @AfterEach
    void tearDownBase() {
        if (setuMock != null && setuMock.isRunning()) {
            setuMock.reset();
            setuMock.stop();
            log.info("SetuMockServer stopped");
        }
        log.info("=== Test teardown complete: {} ===", getClass().getSimpleName());
    }

    /**
     * Override and return {@code true} in test classes that need WireMock-based Setu stubs.
     * Default is {@code false} (integration tests against a live/stubbed backend).
     */
    protected boolean useMockSetu() {
        return false;
    }
}
