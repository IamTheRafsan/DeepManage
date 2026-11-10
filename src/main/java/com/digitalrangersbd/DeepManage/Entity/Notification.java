package com.digitalrangersbd.DeepManage.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "notification")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Notification extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    
    @Column(columnDefinition = "TEXT")
    private String message;
    
    private boolean readStatus = false;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /**
     * Audience type: "ALL" for all tenants, or "SPECIFIC" for one/multiple targeted tenants.
     */
    @Column(name = "target_audience", length = 20, nullable = false)
    private String targetAudience = "ALL";

    /**
     * Target tenant IDs (can be single ID or comma-separated list e.g. "tenant-1,tenant-2,tenant-3").
     */
    @Column(name = "target_tenant_ids", columnDefinition = "TEXT")
    private String targetTenantIds;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;
}
