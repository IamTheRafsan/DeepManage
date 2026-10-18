package com.digitalrangersbd.DeepManage.Dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;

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

    /**
     * The subscription tier the business wants to start on.
     * {@code null} is treated as {@link SubscriptionTier#BASIC} (free tier).
     * If PROFESSIONAL is chosen during sign-up the tenant is created with that
     * tier and status PENDING until the bKash payment is verified.
     */
    private SubscriptionTier subscriptionTier;
}

