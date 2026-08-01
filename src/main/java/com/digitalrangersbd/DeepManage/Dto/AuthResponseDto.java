package com.digitalrangersbd.DeepManage.Dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The response shape for {@code /auth/register} and {@code /auth/login}.
 *
 * <p>{@link #status} has only one value. It is kept rather than dropped because
 * the client branches on it, and because sign-in is the natural place for a
 * second outcome to appear later — an unverified email or an expired trial,
 * say. A client written against a status field absorbs that; one that infers
 * success from the presence of {@code accessToken} does not.
 *
 * <p>Null fields are omitted from the JSON.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthResponseDto(
        Status status,
        String accessToken,
        String refreshToken,
        TenantSummaryDto tenant,
        UserResponseDto user) {

    public enum Status {
        /** Signed in. {@code accessToken} is scoped to {@link #tenant}. */
        AUTHENTICATED
    }

    public static AuthResponseDto authenticated(String accessToken,
                                                String refreshToken,
                                                TenantSummaryDto tenant,
                                                UserResponseDto user) {
        return new AuthResponseDto(Status.AUTHENTICATED, accessToken, refreshToken, tenant, user);
    }
}
