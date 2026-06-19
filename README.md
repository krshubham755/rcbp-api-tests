# RCBP API Test Framework

API test automation for the RCBP (Recharge & Bill Payment) platform.

## Prerequisites

- Java 17+
- Maven 3.8+
- A running RCBP backend at `http://localhost:8080` (or override via config)

## Running Tests

### Run all tests
```bash
mvn test
```

### Run tests by tag (Maven profiles)
```bash
# P0 (smoke) tests only
mvn test -Pp0

# By category
mvn test -Pprepaid
mvn test -Ppostpaid
mvn test -Pcreditcard
```

### Run tests by tag (direct Surefire groups)
```bash
mvn test -Dgroups="p0"
mvn test -Dgroups="p0,prepaid"
mvn test -Dgroups="error"
mvn test -Dgroups="auth"
```

### Run a single test class
```bash
mvn test -Dtest=PrepaidRechargeTests
mvn test -Dtest=PostpaidPaymentTests#test_PP01_happyPath_postpaidPayment_completesSuccessfully
```

## Configuration

Configuration is loaded from `src/test/resources/config.properties`.

Any property can be overridden at runtime via a JVM system property:

```bash
mvn test -Dbase.url=http://staging.rcbp.internal:8080 \
         -Dauth.token=eyJhbGci... \
         -Dpoll.max.wait.seconds=60
```

### Key properties

| Property | Default | Description |
|---|---|---|
| `base.url` | `http://localhost:8080` | RCBP API base URL |
| `auth.token` | _(blank — synthetic JWT used)_ | Bearer token for API calls |
| `jwt.secret` | `test-secret-key-...` | Secret for synthetic JWT generation |
| `user.mobile` | `9876543210` | Mobile matching the auth token |
| `alt.mobile` | `9999999999` | Mobile that does NOT match the token (for mismatch tests) |
| `read.timeout.seconds` | `30` | Standard HTTP read timeout |
| `bill.fetch.timeout.seconds` | `15` | Extended timeout for postpaid/creditCard bill fetch |
| `poll.interval.ms` | `2000` | Payment status poll interval |
| `poll.max.wait.seconds` | `30` | Max wait for payment to reach terminal status |
| `setu.mock.port` | `9090` | WireMock port for Setu simulation |

## Project Structure

```
src/
  main/java/com/rcbp/
    framework/
      config/TestConfig.java        — Configuration loader (file + system properties)
      client/RcbpClient.java        — HTTP client (RestAssured wrapper)
      auth/AuthHelper.java          — JWT token management
      polling/PollingHelper.java    — Payment status polling (Awaitility)
      assertions/RcbpAssertions.java — Domain-aware assertions
      wiremock/SetuMockServer.java  — WireMock lifecycle + pre-built stubs
    models/
      request/                      — Request body POJOs
      response/                     — Response envelope POJOs
    api/
      CatalogueApi.java             — Biller catalogue endpoints
      BillsApi.java                 — Bill fetch endpoint
      RechargeApi.java              — Recharge plan endpoints
      PaymentApi.java               — Payment initiate/confirm/status/webhook
      UserApi.java                  — User connections, recent bills
      TransactionApi.java           — Transaction history and details
    flows/
      PrepaidFlow.java              — Full prepaid recharge flow
      PostpaidFlow.java             — Full postpaid bill payment flow
      CreditCardFlow.java           — Full credit card payment flow

  test/java/com/rcbp/tests/
    BaseTest.java                   — JUnit 5 base class with shared setup
    PrepaidRechargeTests.java       — PR-01 through PR-11
    PostpaidPaymentTests.java       — PP-01 through PP-14
    CreditCardPaymentTests.java     — CC-01 through CC-09
    ErrorCasesTests.java            — EC-01 through EC-14 (cross-cutting)
    AuthTests.java                  — AT-01 through AT-12

  test/resources/
    config.properties               — Test configuration
    logback-test.xml                — Logging configuration
    stubs/                          — WireMock stub JSON files
      setu_bill_fetch_success.json
      setu_bfr002_not_found.json
      setu_bfr007_biller_down.json
      setu_bfr012_already_paid.json
      setu_bpr024_timeout.json
      setu_prepaid_success.json
```

## How to Add a New Test

### Step 1: Create the test method in the appropriate test class

```java
@Test
@Tag("p1")
@Tag("prepaid")
@DisplayName("PR-12: My new scenario description")
void test_PR12_myNewScenario_expectedBehaviour() {
    // 1. Arrange
    FetchBillRequest request = FetchBillRequest.prepaid(BILLER_ID, PLAN_ID, MOBILE);

    // 2. Act
    Response response = billsApi.fetchBill(request);

    // 3. Assert (always check is_success, not just HTTP status)
    RcbpAssertions.assertSuccessResponse(response);
    assertThat(response.jsonPath().getString("data.billId")).isNotBlank();
}
```

### Step 2: Use the appropriate assertion method

| Scenario | Assertion method |
|---|---|
| Success response | `RcbpAssertions.assertSuccessResponse(response)` |
| Business error (any) | `RcbpAssertions.assertErrorResponse(response, "bottomDialog")` |
| Setu-specific error | `RcbpAssertions.assertBfrError(response, "BFR002")` |
| Confirm payment | `RcbpAssertions.assertProcessingStatus(response)` |
| No bill due (BFR012) | `RcbpAssertions.assertIsNoBillDue(response)` |
| Order prefix | `RcbpAssertions.assertOrderPrefix(orderNumber, "BP-")` |
| Auth failure | `RcbpAssertions.assertUnauthorized(response)` |

### Step 3: Add tags and run

```bash
# Run only your new test
mvn test -Dtest=PrepaidRechargeTests#test_PR12_myNewScenario_expectedBehaviour
```

## WireMock Stub Format

Stubs in `src/test/resources/stubs/` use WireMock's JSON mapping format.

### Single mapping file
```json
{
  "request": {
    "method": "POST",
    "url": "/api/v1/bills/fetch-request"
  },
  "response": {
    "status": 200,
    "headers": { "Content-Type": "application/json" },
    "jsonBody": {
      "success": true,
      "data": { "refId": "my-ref-id" }
    }
  }
}
```

### Multiple mappings file (for stateful two-step flows)
```json
{
  "mappings": [
    { "request": {...}, "response": {...} },
    { "request": {...}, "response": {...} }
  ]
}
```

### Loading a stub in a test
```java
@Override
protected boolean useMockSetu() { return true; }

@Test
void myMockedTest() {
    setuMock.stubBillFetchSuccess("my-ref-id");  // pre-built method
    // OR
    setuMock.loadStub("setu_bfr002_not_found.json");  // from file
}
```

## Key Testing Rules

1. **HTTP 200 does not mean success** — always check `is_success` in the response body.
2. **ConfirmPayment always returns `status=processing`** — poll `/payment/status` for the final outcome.
3. **Bill fetch timeout**: postpaid and credit-card bill fetch can take up to 10 s server-side. Use `billsApi.fetchBillAsync()` which sets a 15 s read timeout.
4. **Order prefixes**: `BP-` for bills/creditCard, `RC-` for prepaid recharge.
5. **Credit card mobile**: the mobile in `customerParams` MUST match the JWT user's mobile.
6. **Webhook endpoints have no auth** — `POST /webhook/setu` and `/webhook/payment-status` must NOT be tested with auth assertions.
# rcbp-api-tests
