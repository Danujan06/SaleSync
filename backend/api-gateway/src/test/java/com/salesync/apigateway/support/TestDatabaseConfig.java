package com.salesync.apigateway.support;

import java.sql.Connection;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Wipes and re-migrates the test schema once per Spring context, so every run starts
 * from exactly what the Flyway migrations produce (no leftovers from earlier runs).
 * Refuses to touch any schema whose name does not end in "_test".
 */
@TestConfiguration
public class TestDatabaseConfig {

    @Bean
    FlywayMigrationStrategy cleanMigrateStrategy() {
        return flyway -> {
            String schema;
            try (Connection connection = flyway.getConfiguration().getDataSource().getConnection()) {
                schema = connection.getCatalog();
            } catch (Exception exception) {
                throw new IllegalStateException("Unable to inspect the test database", exception);
            }
            if (schema == null || !schema.endsWith("_test")) {
                throw new IllegalStateException(
                        "Refusing to clean database '" + schema + "': test schemas must end with '_test'");
            }
            flyway.clean();
            flyway.migrate();
        };
    }
}
