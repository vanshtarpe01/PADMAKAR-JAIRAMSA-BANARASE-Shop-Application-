package com.bajimandi.pjb.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AppConfigTest {

    @Test
    @DisplayName("AppConfig should load default metadata properties successfully")
    void testDefaultMetadataProperties() {
        AppConfig config = AppConfig.getInstance();

        assertNotNull(config.getAppName(), "App name should not be null");
        assertEquals("Bajimandi Dalal Management System", config.getAppName());

        assertNotNull(config.getAppSubtitle(), "App subtitle should not be null");
        assertEquals("Mandi Billing and Account Management", config.getAppSubtitle());

        assertNotNull(config.getAppVersion(), "App version should not be null");
        assertFalse(config.getAppVersion().isBlank(), "App version should not be blank");

        assertEquals("en", config.getDefaultLanguage(), "Default language should be English ('en')");
    }

    @Test
    @DisplayName("AppConfig should load valid window boundary dimensions")
    void testWindowDimensions() {
        AppConfig config = AppConfig.getInstance();

        assertTrue(config.getWindowWidth() >= 800.0, "Window width should be at least 800");
        assertTrue(config.getWindowHeight() >= 500.0, "Window height should be at least 500");
        assertTrue(config.getMinWindowWidth() >= 640.0, "Min window width should prevent UI clipping");
        assertTrue(config.getMinWindowHeight() >= 480.0, "Min window height should prevent UI clipping");
    }

    @Test
    @DisplayName("AppConfig should provide non-null database configuration")
    void testDatabaseProperties() {
        AppConfig config = AppConfig.getInstance();

        assertEquals("localhost", config.getDbHost());
        assertEquals(3306, config.getDbPort());
        assertEquals("bajimandi_db", config.getDbName());
        assertNotNull(config.getDbUsername());
        assertNotNull(config.getDbPassword());
        assertTrue(config.getDbTimeoutSeconds() > 0);
    }
}

