package com.digitalrangersbd.DeepManage.Entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Platform-level key/value configuration store.
 *
 * <p>Does NOT extend {@link BaseEntity} — this is not tenant-scoped data.
 * Rows here belong to the platform, not to any individual business.
 *
 * <p>Example key: {@code training_video_url}
 */
@Entity
@Table(name = "app_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AppConfig {

    @Id
    @Column(name = "config_key", length = 100)
    private String configKey;

    @Column(name = "config_value", columnDefinition = "TEXT")
    private String configValue;

    @Column(name = "updated_at")
    private Instant updatedAt;
}

