package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Entity.AppConfig;
import com.digitalrangersbd.DeepManage.Repository.AppConfigRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

/**
 * Exposes remotely-configurable app settings.
 *
 * <ul>
 *   <li>{@code GET  /app-config/training-video-url} — public (no auth).
 *       The Flutter customer app calls this at startup without a token.</li>
 *   <li>{@code PUT  /admin/app-config/training-video-url} — admin-only.
 *       Requires the {@code X-Admin-Secret} header.</li>
 * </ul>
 */
@RestController
public class AppConfigController {

    private static final String KEY_VIDEO_URL  = "training_video_url";
    private static final String FALLBACK_URL   = "https://youtu.be/vL9MGKMpIX0";

    private final AppConfigRepository repo;

    @Value("${deepmanage.admin.secret-key:ShopAideAdminSecret2026!}")
    private String adminSecretKey;

    public AppConfigController(AppConfigRepository repo) {
        this.repo = repo;
    }

    // -----------------------------------------------------------------------
    // Public endpoint — no authentication required
    // -----------------------------------------------------------------------

    /**
     * Returns the current training-video URL so the Flutter app can fetch
     * it dynamically without hardcoding the link.
     */
    @GetMapping("/app-config/training-video-url")
    public ResponseEntity<Map<String, String>> getTrainingVideoUrl() {
        String url = repo.findById(KEY_VIDEO_URL)
                .map(AppConfig::getConfigValue)
                .orElse(FALLBACK_URL);
        return ResponseEntity.ok(Map.of("url", url));
    }

    // -----------------------------------------------------------------------
    // Admin endpoint — X-Admin-Secret required
    // -----------------------------------------------------------------------

    /**
     * Allows the platform admin to update the training-video URL from the
     * admin Flutter app. The new URL is immediately visible to all users.
     */
    @PutMapping("/admin/app-config/training-video-url")
    public ResponseEntity<Map<String, String>> setTrainingVideoUrl(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret,
            @RequestBody Map<String, String> body) {

        if (secret == null || !secret.equals(adminSecretKey)) {
            return ResponseEntity.status(403)
                    .body(Map.of("error", "Forbidden"));
        }

        String newUrl = body.getOrDefault("url", "").trim();
        if (newUrl.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "url must not be blank"));
        }

        AppConfig config = repo.findById(KEY_VIDEO_URL)
                .orElse(new AppConfig(KEY_VIDEO_URL, null, null));
        config.setConfigValue(newUrl);
        config.setUpdatedAt(Instant.now());
        repo.save(config);

        return ResponseEntity.ok(Map.of("message", "Updated successfully", "url", newUrl));
    }
}

