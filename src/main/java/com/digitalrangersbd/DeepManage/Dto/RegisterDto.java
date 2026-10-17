package com.digitalrangersbd.DeepManage.Dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Body of {@code POST /auth/register}. */
@Getter
@Setter
@NoArgsConstructor
public class RegisterDto {

    @NotBlank
    @Size(max = 190)
    @Email
    private String email;

    @NotBlank
    @Size(min = 8, max = 100)
    private String password;

    /** The owner's display name (used as the tenant-local User's first name). */
    @NotBlank
    @Size(max = 100)
    private String displayName;

    /** The business name. */
    @NotBlank
    @Size(max = 200)
    private String businessName;

    @Size(max = 50)
    private String phoneNumber;
}

