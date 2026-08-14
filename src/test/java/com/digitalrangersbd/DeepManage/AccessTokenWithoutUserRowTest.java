package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Enum.TokenType;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Signing in through a membership that has no tenant-local user row.
 *
 * <p>{@code Membership.user_id} is nullable and {@code LoginService.loadProfile}
 * handles its absence on purpose — "a membership whose user was deleted should
 * not make signing in impossible". Token generation did not: it assembled the
 * claims with {@code Map.of}, which throws {@code NullPointerException} on a
 * null value. So the supported case produced a 500 from {@code /auth/login} and
 * — because the catch-all handler logged nothing — an empty
 * {@code "message": null} body with no stack trace anywhere.
 *
 * <p>Nothing authorises off the claim: {@code JwtAuthFilter} reads the user from
 * the membership row it already loads. Omitting it is therefore safe, and the
 * token stays usable.
 */
@SpringBootTest
@ActiveProfiles("test")
class AccessTokenWithoutUserRowTest {

    @Autowired JwtService jwtService;

    @Test
    void tokenIsIssuedWhenTheMembershipHasNoUserRow() {
        String accountId = UUID.randomUUID().toString();
        String tenantId = UUID.randomUUID().toString();

        String token = jwtService.generateAccessToken("nouser@test.com", accountId, tenantId, null);

        assertThat(jwtService.extractTokenType(token)).isEqualTo(TokenType.ACCESS);
        assertThat(jwtService.extractAccountId(token)).isEqualTo(accountId);
        assertThat(jwtService.extractTenantId(token))
                .as("the tenant claim is what the whole filter chain trusts")
                .isEqualTo(tenantId);
        assertThat(jwtService.extractUserId(token))
                .as("absent rather than present-and-null")
                .isNull();
    }

    @Test
    void theUserClaimStillRoundTripsWhenThereIsOne() {
        String token = jwtService.generateAccessToken(
                "withuser@test.com", UUID.randomUUID().toString(), UUID.randomUUID().toString(), "abc12345User0001");

        assertThat(jwtService.extractUserId(token)).isEqualTo("abc12345User0001");
    }

    /** The one claim that is never optional: without it the token grants nothing. */
    @Test
    void aTokenStillCannotBeIssuedWithoutATenant() {
        assertThatThrownBy(() -> jwtService.generateAccessToken(
                "notenant@test.com", UUID.randomUUID().toString(), null, "abc12345User0001"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
