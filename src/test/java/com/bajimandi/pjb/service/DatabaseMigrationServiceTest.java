package com.bajimandi.pjb.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseMigrationServiceTest {

    @Test
    @DisplayName("DatabaseMigrationService should successfully parse Schema V1 DDL statements from classpath")
    void testParseSchemaV1Statements() {
        List<String> statements = DatabaseMigrationService.parseStatementsFromClasspath("/sql/02_schema_v1.sql");

        assertNotNull(statements);
        assertEquals(6, statements.size(), "Schema V1 script must contain exactly 6 CREATE TABLE statements");

        for (String stmt : statements) {
            assertTrue(stmt.startsWith("CREATE TABLE IF NOT EXISTS"), "Each statement must be a CREATE TABLE statement: " + stmt);
        }
    }

    @Test
    @DisplayName("DatabaseMigrationService should successfully parse Seed Master Data statements from classpath")
    void testParseSeedMasterDataStatements() {
        List<String> statements = DatabaseMigrationService.parseStatementsFromClasspath("/sql/03_seed_master_data.sql");

        assertNotNull(statements);
        assertEquals(4, statements.size(), "Seed script must contain exactly 4 INSERT statements");

        for (String stmt : statements) {
            assertTrue(stmt.startsWith("INSERT INTO"), "Each statement must be an INSERT statement: " + stmt);
        }
    }

    @Test
    @DisplayName("DatabaseMigrationService should handle offline database safely without throwing unhandled exceptions")
    void testMigrationOfflineHandling() {
        DatabaseMigrationService service = new DatabaseMigrationService();
        DatabaseMigrationService.MigrationResult result = service.migrate();

        assertNotNull(result);
        assertNotNull(result.getMessage());
    }
}

