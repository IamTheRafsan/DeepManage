package com.digitalrangersbd.DeepManage.Global;

import org.flywaydb.core.Flyway;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Runs {@code flyway.repair()} before every {@code flyway.migrate()}.
 *
 * <p>This clears any failed-migration rows from {@code flyway_schema_history}
 * so that a corrected script can be re-applied on the next startup without
 * manual database intervention. Safe to leave in permanently — repair is a
 * no-op when there is nothing to fix.
 */
@Configuration
public class FlywayRepairConfig {

    @Bean
    public FlywayMigrationStrategy repairThenMigrate() {
        return flyway -> {
            flyway.repair();
            flyway.migrate();
        };
    }
}

