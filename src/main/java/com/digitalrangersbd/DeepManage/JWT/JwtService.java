package com.digitalrangersbd.DeepManage.JWT;

import com.digitalrangersbd.DeepManage.Enum.TokenType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Issues and validates the JSON Web Tokens used for authentication.
 *
 * <p>Once several businesses share one backend, a forged or stale token is no
 * longer a nuisance — it is a read of another company's financial records. Two
 * properties therefore matter more than they did in a single-shop deployment:
 *
 * <ul>
 *   <li>The signing key comes from configuration, never from source. A key
 *       committed to git can be used by anyone who has seen the repository to
 *       mint a token for any tenant.</li>
 *   <li>Access tokens are short-lived. A token that outlives the membership it
 *       was issued against keeps working after that membership is revoked.</li>
 * </ul>
 *
 * <p>Every access token is scoped to exactly one tenant. Switching businesses
 * means obtaining a new token, not mutating the current one.
 */
@Service
public class JwtService {

    /**
     * The key that shipped hardcoded in this class and is preserved in git
     * history. Treated as public knowledge: booting with it is refused.
     */
    private static final String COMPROMISED_KEY =
            "mysecretkeymysecretkeymysecretkeymysecretkey";

    /** HS256 requires a key of at least 256 bits. */
    private static final int MINIMUM_KEY_BYTES = 32;

    public static final String CLAIM_ACCOUNT_ID = "accountId";
    public static final String CLAIM_TENANT_ID = "tenantId";
    public static final String CLAIM_USER_ID = "userId";
    public static final String CLAIM_TOKEN_TYPE = "typ";

    private final Key signingKey;
    private final Duration accessTokenValidity;
    private final Duration refreshTokenValidity;

    public JwtService(
            @Value("${deepmanage.jwt.secret:}") String secret,
            @Value("${deepmanage.jwt.access-token-validity:1h}") Duration accessTokenValidity,
            @Value("${deepmanage.jwt.refresh-token-validity:30d}") Duration refreshTokenValidity) {

        this.signingKey = buildSigningKey(secret);
        this.accessTokenValidity = accessTokenValidity;
        this.refreshTokenValidity = refreshTokenValidity;
    }

    /**
     * Fails startup rather than allowing a deployment that cannot keep tenants
     * apart. A misconfigured key is far cheaper to find here than in a breach.
     */
    private static Key buildSigningKey(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "deepmanage.jwt.secret is not set. Generate one with "
                            + "`openssl rand -base64 48` and supply it via the "
                            + "DEEPMANAGE_JWT_SECRET environment variable.");
        }
        if (COMPROMISED_KEY.equals(secret)) {
            throw new IllegalStateException(
                    "deepmanage.jwt.secret is the key that was previously hardcoded in "
                            + "source and committed to git. It must be considered public. "
                            + "Generate a new one with `openssl rand -base64 48`.");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MINIMUM_KEY_BYTES) {
            throw new IllegalStateException(
                    "deepmanage.jwt.secret must be at least " + MINIMUM_KEY_BYTES
                            + " bytes for HS256; got " + keyBytes.length + ".");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * Full API access for one business.
     *
     * @param userId the tenant-local {@code User} row for this account, used for
     *               audit attribution (created_by, updated_by). May be
     *               {@code null}: {@code Membership.user_id} is nullable, and
     *               {@code LoginService} deliberately still signs in a
     *               membership whose user row is missing. The claim is then
     *               omitted rather than written as null — {@code Map.of} rejects
     *               null values, so building it unconditionally turned that
     *               supported case into a 500 at the moment of sign-in.
     *               Nothing authorises off this claim; {@code JwtAuthFilter}
     *               reads the user from the membership row itself.
     */
    public String generateAccessToken(String email, String accountId, String tenantId, String userId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("An access token must be scoped to a tenant.");
        }
        Map<String, Object> claims = new HashMap<>();
        claims.put(CLAIM_TOKEN_TYPE, TokenType.ACCESS.name());
        claims.put(CLAIM_ACCOUNT_ID, accountId);
        claims.put(CLAIM_TENANT_ID, tenantId);
        if (userId != null) {
            claims.put(CLAIM_USER_ID, userId);
        }
        return build(email, accessTokenValidity, claims);
    }

    /** Exchangeable for a fresh access token. Deliberately carries no tenant. */
    public String generateRefreshToken(String email, String accountId) {
        return build(email, refreshTokenValidity, Map.of(
                CLAIM_TOKEN_TYPE, TokenType.REFRESH.name(),
                CLAIM_ACCOUNT_ID, accountId));
    }

    private String build(String subject, Duration validity, Map<String, Object> claims) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + validity.toMillis()))
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    public String extractAccountId(String token) {
        return extractAllClaims(token).get(CLAIM_ACCOUNT_ID, String.class);
    }

    public String extractTenantId(String token) {
        return extractAllClaims(token).get(CLAIM_TENANT_ID, String.class);
    }

    public String extractUserId(String token) {
        return extractAllClaims(token).get(CLAIM_USER_ID, String.class);
    }

    /** Returns {@code null} when the claim is absent or unrecognised. */
    public TokenType extractTokenType(String token) {
        String raw = extractAllClaims(token).get(CLAIM_TOKEN_TYPE, String.class);
        if (raw == null) {
            return null;
        }
        try {
            return TokenType.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    /**
     * Verifies signature and expiry. Says nothing about whether the token is of
     * the right {@link TokenType} for the endpoint being called — callers must
     * check that themselves.
     */
    public boolean isTokenValid(String token) {
        try {
            extractAllClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /** True only for a signed, unexpired token of the given type. */
    public boolean isTokenOfType(String token, TokenType expected) {
        try {
            String raw = extractAllClaims(token).get(CLAIM_TOKEN_TYPE, String.class);
            return expected.name().equals(raw);
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }
}
