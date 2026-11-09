package com.bajimandi.pjb.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("NavigationManager Architecture Tests")
class NavigationManagerTest {

    @Test
    @DisplayName("NavigationManager should return non-null singleton instance")
    void testSingletonInstance() {
        NavigationManager instance1 = NavigationManager.getInstance();
        NavigationManager instance2 = NavigationManager.getInstance();

        assertNotNull(instance1);
        assertSame(instance1, instance2, "NavigationManager must be a singleton");
    }

    @Test
    @DisplayName("Clearing view cache should execute without exceptions")
    void testClearCache() {
        NavigationManager manager = NavigationManager.getInstance();
        assertDoesNotThrow(manager::clearCache);
    }
}

