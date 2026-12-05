package com.dsaviz.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DataSourceSettingsTests {

    @Test
    void usesDatabaseUrlWhenNoExplicitDatasourceIsConfigured() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgres://test-user:test-pass@localhost:5432/testdb");

        DataSourceSettings settings = new DataSourceSettings(environment);

        assertEquals("jdbc:postgresql://localhost:5432/testdb", settings.getJdbcUrl());
        assertEquals("test-user", settings.getUsername());
        assertEquals("test-pass", settings.getPassword());
    }

    @Test
    void failsClearlyWhenNoDatabaseIsConfigured() {
        assertThrows(IllegalStateException.class,
                () -> new DataSourceSettings(new MockEnvironment()));
    }
}
