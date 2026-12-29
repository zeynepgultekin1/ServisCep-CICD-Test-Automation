package com.serviscep.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

class PostgresTestDatabaseGuardTests {

    @Test
    void assertPostgres_rejectsH2Database() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:postgres-guard-test");

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> PostgresTestDatabaseGuard.assertPostgres(dataSource)
        );

        assertTrue(exception.getMessage().contains("H2"));
    }
}
