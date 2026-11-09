package com.bajimandi.pjb.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConfigTest {

    @Test
    @DisplayName("DatabaseConfig should generate a syntactically valid MySQL JDBC URL")
    void testJdbcUrlGeneration() {
        String url = DatabaseConfig.getJdbcUrl();

        assertNotNull(url, "JDBC URL should not be null");
        assertTrue(url.startsWith("jdbc:mysql://localhost:3306/bajimandi_db"), "URL should target local bajimandi_db");
        assertTrue(url.contains("useSSL=false"));
        assertTrue(url.contains("allowPublicKeyRetrieval=true"));
    }

    @Test
    @DisplayName("DatabaseConfig testConnection() should return a non-null result and not throw uncaught exceptions")
    void testConnectionValidationSafeHandling() {
        // Even if local MySQL service is stopped or not yet configured,
        // testConnection() must handle the failure gracefully.
        DatabaseConfig.ConnectionValidationResult result = DatabaseConfig.testConnection();

        assertNotNull(result, "ConnectionValidationResult should never be null");
        assertNotNull(result.getMessage(), "Result message should not be null");
        assertNotNull(result.getDetails(), "Result details should not be null");
    }
}

