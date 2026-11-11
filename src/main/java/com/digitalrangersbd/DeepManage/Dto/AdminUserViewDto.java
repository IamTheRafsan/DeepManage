package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserViewDto {
    private String accountId;
    private String email;
    private String displayName;
    private String phoneNumber;
    private String status;
    private boolean emailVerified;
    private Instant createdAt;
    private Instant lastLoginAt;
    private String tenantId;
    private String shopName;
    private String shopSlug;
    private String role;
}

