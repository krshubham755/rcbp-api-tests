package com.rcbp.framework.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Central configuration loader for the RCBP API test framework.
 *
 * <p>Configuration is loaded from {@code src/test/resources/config.properties} and can be
 * overridden by system properties (e.g., {@code -Dbase.url=http://...}) for CI environments.
 *
 * <p>This class is a singleton — use {@link #getInstance()} to obtain the shared instance.
 */
public final class TestConfig {

    private static final Logger log = LoggerFactory.getLogger(TestConfig.class);
    private static final String CONFIG_FILE = "config.properties";

    private static volatile TestConfig instance;

    private final Properties properties;

    // Config keys
    public static final String KEY_BASE_URL             = "base.url";
    public static final String KEY_AUTH_TOKEN           = "auth.token";
    public static final String KEY_JWT_SECRET           = "jwt.secret";
    public static final String KEY_SETU_MOCK_PORT       = "setu.mock.port";
    public static final String KEY_READ_TIMEOUT         = "read.timeout.seconds";
    public static final String KEY_CONNECT_TIMEOUT      = "connect.timeout.seconds";
    public static final String KEY_BILL_FETCH_TIMEOUT   = "bill.fetch.timeout.seconds";
    public static final String KEY_POLL_INTERVAL_MS     = "poll.interval.ms";
    public static final String KEY_POLL_MAX_WAIT_SEC    = "poll.max.wait.seconds";
    public static final String KEY_USER_MOBILE          = "user.mobile";
    public static final String KEY_ALT_MOBILE           = "alt.mobile";

    // Defaults
    private static final String DEFAULT_BASE_URL             = "http://localhost:8080";
    private static final String DEFAULT_SETU_MOCK_PORT       = "9090";
    private static final String DEFAULT_READ_TIMEOUT         = "30";
    private static final String DEFAULT_CONNECT_TIMEOUT      = "10";
    private static final String DEFAULT_BILL_FETCH_TIMEOUT   = "15";
    private static final String DEFAULT_POLL_INTERVAL_MS     = "2000";
    private static final String DEFAULT_POLL_MAX_WAIT_SEC    = "30";
    private static final String DEFAULT_USER_MOBILE          = "9876543210";
    private static final String DEFAULT_ALT_MOBILE           = "9999999999";

    private TestConfig() {
        properties = new Properties();
        loadFromFile();
    }

    /** Returns the singleton instance (thread-safe double-checked locking). */
    public static TestConfig getInstance() {
        if (instance == null) {
            synchronized (TestConfig.class) {
                if (instance == null) {
                    instance = new TestConfig();
                }
            }
        }
        return instance;
    }

    private void loadFromFile() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(CONFIG_FILE)) {
            if (is != null) {
                properties.load(is);
                log.info("Loaded configuration from {}", CONFIG_FILE);
            } else {
                log.warn("Config file '{}' not found on classpath — using defaults/system properties only", CONFIG_FILE);
            }
        } catch (IOException e) {
            log.error("Failed to load config file '{}': {}", CONFIG_FILE, e.getMessage());
        }
    }

    /**
     * Returns the value for {@code key}. Lookup order:
     * <ol>
     *   <li>JVM system property ({@code -Dkey=value})</li>
     *   <li>config.properties file</li>
     *   <li>{@code defaultValue}</li>
     * </ol>
     */
    public String get(String key, String defaultValue) {
        String sysVal = System.getProperty(key);
        if (sysVal != null && !sysVal.isBlank()) {
            return sysVal.trim();
        }
        return properties.getProperty(key, defaultValue).trim();
    }

    public String get(String key) {
        return get(key, "");
    }

    // ── Typed convenience methods ──────────────────────────────────────────────

    public String getBaseUrl() {
        return get(KEY_BASE_URL, DEFAULT_BASE_URL);
    }

    public String getAuthToken() {
        return get(KEY_AUTH_TOKEN);
    }

    public String getJwtSecret() {
        return get(KEY_JWT_SECRET, "test-secret-key-for-local-development-only");
    }

    public int getSetuMockPort() {
        return Integer.parseInt(get(KEY_SETU_MOCK_PORT, DEFAULT_SETU_MOCK_PORT));
    }

    public int getReadTimeoutSeconds() {
        return Integer.parseInt(get(KEY_READ_TIMEOUT, DEFAULT_READ_TIMEOUT));
    }

    public int getConnectTimeoutSeconds() {
        return Integer.parseInt(get(KEY_CONNECT_TIMEOUT, DEFAULT_CONNECT_TIMEOUT));
    }

    /** Longer timeout used specifically for postpaid/credit-card bill fetch (async up to 10 s). */
    public int getBillFetchTimeoutSeconds() {
        return Integer.parseInt(get(KEY_BILL_FETCH_TIMEOUT, DEFAULT_BILL_FETCH_TIMEOUT));
    }

    public long getPollIntervalMs() {
        return Long.parseLong(get(KEY_POLL_INTERVAL_MS, DEFAULT_POLL_INTERVAL_MS));
    }

    public int getPollMaxWaitSeconds() {
        return Integer.parseInt(get(KEY_POLL_MAX_WAIT_SEC, DEFAULT_POLL_MAX_WAIT_SEC));
    }

    public String getUserMobile() {
        return get(KEY_USER_MOBILE, DEFAULT_USER_MOBILE);
    }

    /** An alternative mobile number that does NOT match the JWT user's mobile (for mismatch tests). */
    public String getAltMobile() {
        return get(KEY_ALT_MOBILE, DEFAULT_ALT_MOBILE);
    }

    @Override
    public String toString() {
        return String.format(
            "TestConfig{baseUrl='%s', setuMockPort=%d, readTimeout=%ds, connectTimeout=%ds, billFetchTimeout=%ds}",
            getBaseUrl(), getSetuMockPort(), getReadTimeoutSeconds(), getConnectTimeoutSeconds(), getBillFetchTimeoutSeconds()
        );
    }
}
