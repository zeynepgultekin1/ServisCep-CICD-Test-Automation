package com.serviscep.service;

import java.sql.SQLException;
import javax.sql.DataSource;

public final class PostgresTestDatabaseGuard {

    private PostgresTestDatabaseGuard() {
    }

    public static void assertPostgres(DataSource dataSource) {
        try (var connection = dataSource.getConnection()) {
            String databaseProduct = connection.getMetaData().getDatabaseProductName();
            if (!"PostgreSQL".equals(databaseProduct)) {
                throw new IllegalStateException(
                        "Integration tests require PostgreSQL, but connected to "
                                + databaseProduct + ".");
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not verify the integration test database.", exception);
        }
    }
}
