package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminCreateNotificationDto {
    private String title;
    private String message;
    private String imageUrl;
    private String targetAudience; // "ALL" or "SPECIFIC"
    private String targetTenantIds; // comma-separated tenant IDs or single ID
}

