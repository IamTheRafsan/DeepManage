-- Platform-level key/value configuration table.
-- Not tenant-scoped — used for settings that apply across all businesses.
CREATE TABLE IF NOT EXISTS app_config (
    config_key   VARCHAR(100) PRIMARY KEY,
    config_value TEXT,
    updated_at   DATETIME DEFAULT NOW()
);

-- Seed the default training video URL (upsert-safe).
INSERT INTO app_config (config_key, config_value, updated_at)
VALUES ('training_video_url', 'https://youtu.be/vL9MGKMpIX0', NOW())
ON DUPLICATE KEY UPDATE config_key = config_key;

