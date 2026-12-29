package com.serviscep;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.serviscep.service.PostgresTestDatabaseGuard;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ServisCepApplicationTests {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void verifyPostgresDatabase() {
        PostgresTestDatabaseGuard.assertPostgres(dataSource);
    }

    @Test
    void migrationCreatesSchemaAndSeedsRoles() {
        Integer roleCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roller", Integer.class);

        assertEquals(3, roleCount);
    }
}
