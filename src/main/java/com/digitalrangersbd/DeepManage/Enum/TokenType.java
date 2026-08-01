package com.digitalrangersbd.DeepManage.Enum;

/**
 * Distinguishes the tokens issued by {@code JwtService}.
 *
 * <p>Carried as a claim and checked wherever a token is accepted, so that one
 * handed out for one purpose cannot be replayed for another. A refresh token in
 * particular carries no tenant, and must never be mistaken for an access token
 * that simply forgot to set one.
 */
public enum TokenType {

    /** Full API access, scoped to exactly one tenant. */
    ACCESS,

    /** Long-lived, exchangeable for a new ACCESS token. Carries no tenant. */
    REFRESH
}
