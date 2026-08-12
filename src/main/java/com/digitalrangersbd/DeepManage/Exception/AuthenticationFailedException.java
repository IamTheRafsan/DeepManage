package com.digitalrangersbd.DeepManage.Exception;

/**
 * Sign-in, tenant selection, or tenant switching was refused.
 *
 * <p>Carries a message safe to show the caller. Deliberately does not
 * distinguish "no such account" from "wrong password", or "no such business"
 * from "you have no access to it" — separating those turns the auth endpoints
 * into a way to enumerate who and what exists on the platform.
 */
public class AuthenticationFailedException extends RuntimeException {
    public AuthenticationFailedException(String message) {
        super(message);
    }
}
