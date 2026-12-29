package com.serviscep;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ServisCepApplicationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void migrationCreatesSchemaAndSeedsRoles() {
        Integer roleCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roller", Integer.class);

        assertEquals(3, roleCount);
    }
}
