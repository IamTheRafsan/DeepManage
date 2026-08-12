package com.digitalrangersbd.DeepManage.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * An administrator setting someone else's password for them.
 *
 * <p>Deliberately not {@link ChangePasswordDto}: there is no current password
 * here, because the whole reason this exists is that nobody knows it. The
 * authority to do it comes from the caller's {@code UPDATE_USER} permission
 * instead, which is why it is a separate endpoint rather than a field on the
 * general user update — a password change should be an act on its own, not
 * something that can ride along unnoticed with an edit to a phone number.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResetPasswordDto {

    @NotBlank(message = "New password is required")
    @Pattern(regexp = "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).{8,}$",
            message = "Password must contain at least 8 characters, one uppercase, one lowercase, and one number")
    private String newPassword;
}
