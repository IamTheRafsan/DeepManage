package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.LoginDto;
import com.digitalrangersbd.DeepManage.Dto.RefreshTokenDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Exception.AuthenticationFailedException;
import com.digitalrangersbd.DeepManage.Service.LoginService;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Registration and sign-in.
 *
 * <p>Both endpoints sit under {@code /auth/**}, which the security config
 * permits without authentication, and both end with a tenant-scoped access
 * token in hand. Nothing here reads an inbound token, so there is no bearer to
 * validate — that is the filter chain's job everywhere else.
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final LoginService loginService;
    private final RegistrationService registrationService;

    public AuthController(LoginService loginService, RegistrationService registrationService) {
        this.loginService = loginService;
        this.registrationService = registrationService;
    }

    /** Provisions a new business and signs the owner in immediately. */
    @PostMapping("/register")
    public ResponseEntity<AuthResponseDto> register(@Valid @RequestBody RegisterDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(registrationService.register(dto));
    }

    /**
     * Verifies credentials and returns a token scoped to the caller's business.
     *
     * <p>Always {@code AUTHENTICATED} or an error — there is no intermediate
     * outcome. One person belongs to one business, so there is never a list to
     * choose from; the picker response and its companion select/switch
     * endpoints were removed rather than left as an unreachable branch.
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponseDto> login(@Valid @RequestBody LoginDto dto) {
        return ResponseEntity.ok(loginService.login(dto));
    }

    /**
     * Exchanges a refresh token for a fresh access token, without asking for the
     * password again.
     *
     * <p>Unauthenticated, like the two above, and necessarily so: the caller
     * reaches here precisely because the access token the filter chain would
     * check has expired. The refresh token in the body is the credential.
     *
     * <p>A failure comes back as 401 via the handler below, which is the signal
     * the client already treats as "clear the session and show login" — the
     * correct outcome when a refresh token is expired, tampered with, or belongs
     * to an account whose access has since been withdrawn.
     */
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponseDto> refresh(@Valid @RequestBody RefreshTokenDto dto) {
        return ResponseEntity.ok(loginService.refresh(dto.getRefreshToken()));
    }

    /**
     * 401 rather than the 400 the old controller returned for every failure: the
     * Flutter client already treats 401 as "clear the session and show login",
     * and a rejected token should take that path.
     */
    @ExceptionHandler(AuthenticationFailedException.class)
    public ResponseEntity<Map<String, String>> handleAuthFailure(AuthenticationFailedException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", e.getMessage()));
    }
}
