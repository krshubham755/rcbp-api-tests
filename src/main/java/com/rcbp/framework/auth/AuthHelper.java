package com.rcbp.framework.auth;

import com.rcbp.framework.config.TestConfig;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Manages JWT tokens for API test authentication.
 *
 * <p>In most cases, the token is loaded from {@code config.properties / auth.token}. For
 * tests that need specific payloads (credit-card mobile mismatch, expired token), this helper
 * can generate synthetic JWTs signed with the configured {@code jwt.secret}.
 */
public final class AuthHelper {

    private static final Logger log = LoggerFactory.getLogger(AuthHelper.class);

    private final TestConfig config;
    private final SecretKey signingKey;

    public AuthHelper() {
        this.config = TestConfig.getInstance();
        this.signingKey = Keys.hmacShaKeyFor(
            config.getJwtSecret().getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * Returns the primary bearer token. Prefers the token from {@code config.properties};
     * if absent, generates a valid synthetic token for the configured user mobile.
     */
    public String getToken() {
        String configured = config.getAuthToken();
        if (configured != null && !configured.isBlank()) {
            return configured;
        }
        log.warn("No auth.token in config — generating synthetic JWT for mobile={}", config.getUserMobile());
        return generateToken(config.getUserMobile(), 3600);
    }

    /**
     * Returns a JWT that expired 1 hour ago. Used to verify that the API rejects
     * requests with expired tokens (HTTP 401).
     */
    public String getExpiredToken() {
        return generateToken(config.getUserMobile(), -3600);
    }

    /**
     * Returns a valid JWT whose subject / mobile claim is set to {@code mobile}.
     * Used for credit-card mobile-mismatch tests.
     *
     * @param mobile the mobile number to embed in the JWT claims
     */
    public String getTokenForMobile(String mobile) {
        return generateToken(mobile, 3600);
    }

    /**
     * Returns an obviously invalid token string (not a parseable JWT at all).
     * Used to test that the API rejects malformed Authorization headers.
     */
    public String getMalformedToken() {
        return "not.a.valid.jwt.token";
    }

    /**
     * Returns the Bearer header value (i.e., {@code "Bearer <token>"}) for the primary token.
     */
    public String getBearerHeader() {
        return "Bearer " + getToken();
    }

    // ── Internal ───────────────────────────────────────────────────────────────

    private String generateToken(String mobile, long expiryOffsetSeconds) {
        long nowMillis = System.currentTimeMillis();
        Date now = new Date(nowMillis);
        Date expiry = new Date(nowMillis + expiryOffsetSeconds * 1000L);

        Map<String, Object> claims = new HashMap<>();
        claims.put("mobile", mobile);
        claims.put("user_id", "test-user-" + mobile);

        return Jwts.builder()
            .claims(claims)
            .subject(mobile)
            .issuedAt(now)
            .expiration(expiry)
            .signWith(signingKey)
            .compact();
    }
}
