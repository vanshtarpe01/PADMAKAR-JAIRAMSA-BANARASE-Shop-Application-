package com.bajimandi.pjb.dao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseInitializerTest {

    @Test
    @DisplayName("DatabaseInitializer should parse all 16 table creation DDL statements from 02_create_tables.sql")
    void testParseCreateTablesScript() {
        List<String> statements = DatabaseInitializer.parseStatements("/database/02_create_tables.sql");

        assertNotNull(statements);
        // USE bajimandi_db + 16 CREATE TABLE statements = 17 statements
        assertTrue(statements.size() >= 16, "Should contain at least 16 CREATE TABLE statements");

        long createTableCount = statements.stream()
                .filter(s -> s.toUpperCase().startsWith("CREATE TABLE"))
                .count();
        assertEquals(16, createTableCount, "Script must create exactly 16 tables");
    }

    @Test
    @DisplayName("DatabaseInitializer should parse indexes and constraints from 03_indexes_and_constraints.sql")
    void testParseIndexesAndConstraintsScript() {
        List<String> statements = DatabaseInitializer.parseStatements("/database/03_indexes_and_constraints.sql");

        assertNotNull(statements);
        assertFalse(statements.isEmpty());

        long alterTableCount = statements.stream()
                .filter(s -> s.toUpperCase().startsWith("ALTER TABLE"))
                .count();
        assertTrue(alterTableCount > 0, "Must contain ALTER TABLE statements for check constraints");

        long createIndexCount = statements.stream()
                .filter(s -> s.toUpperCase().startsWith("CREATE INDEX"))
                .count();
        assertTrue(createIndexCount > 0, "Must contain CREATE INDEX statements");
    }

    @Test
    @DisplayName("DatabaseInitializer should parse initial master data statements from 04_initial_master_data.sql")
    void testParseInitialMasterDataScript() {
        List<String> statements = DatabaseInitializer.parseStatements("/database/04_initial_master_data.sql");

        assertNotNull(statements);
        assertFalse(statements.isEmpty());

        long insertCount = statements.stream()
                .filter(s -> s.toUpperCase().startsWith("INSERT INTO"))
                .count();
        assertEquals(4, insertCount, "Must contain 4 INSERT batches (app_users, shop_settings, expense_categories, commodities)");

        // Seed script must never overwrite existing passwords, shop settings, or Marathi translations on restart
        String joined = String.join("\n", statements);
        assertFalse(joined.contains("VALUES(`password_hash`)"), "Seed script must not overwrite app_users.password_hash");
        assertFalse(joined.contains("VALUES(`shop_name`)"), "Seed script must not overwrite shop_settings.shop_name");
        assertFalse(joined.contains("VALUES(`owner_name`)"), "Seed script must not overwrite shop_settings.owner_name");
        assertFalse(joined.contains("VALUES(`marathi_name`)"), "Seed script must not overwrite custom Marathi names");
    }

    @Test
    @DisplayName("DatabaseInitializer initializeDatabase should handle offline database gracefully")
    void testInitializeOfflineHandling() {
        DatabaseInitializer initializer = new DatabaseInitializer();
        DatabaseInitializer.InitializationResult result = initializer.initializeDatabase();

        assertNotNull(result);
        assertNotNull(result.getMessage());
    }
}

