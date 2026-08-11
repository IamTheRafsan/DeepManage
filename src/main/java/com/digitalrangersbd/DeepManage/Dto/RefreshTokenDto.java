package com.digitalrangersbd.DeepManage.Dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The refresh token being traded in for a new access token.
 *
 * <p>In the body rather than an {@code Authorization} header, because
 * {@code /auth/**} is unauthenticated: a bearer header on this route would be
 * ignored by the filter chain and read here anyway, which reads as though the
 * request were authenticated when it is not.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RefreshTokenDto {

    @NotBlank(message = "A refresh token is required")
    private String refreshToken;
}
