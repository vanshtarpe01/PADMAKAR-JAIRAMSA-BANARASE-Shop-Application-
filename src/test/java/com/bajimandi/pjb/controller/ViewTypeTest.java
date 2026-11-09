package com.bajimandi.pjb.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ViewType Navigation Enum Tests")
class ViewTypeTest {

    @Test
    @DisplayName("Should contain all 14 core navigation view types")
    void testAllViewTypesPresent() {
        ViewType[] types = ViewType.values();
        assertEquals(14, types.length, "Must have exactly 14 navigation view types");

        assertNotNull(ViewType.valueOf("DASHBOARD"));
        assertNotNull(ViewType.valueOf("FARMERS"));
        assertNotNull(ViewType.valueOf("FARMER_BILLS"));
        assertNotNull(ViewType.valueOf("PAYMENTS"));
        assertNotNull(ViewType.valueOf("FARMER_LEDGER"));
        assertNotNull(ViewType.valueOf("CUSTOMERS"));
        assertNotNull(ViewType.valueOf("CUSTOMER_SALE"));
        assertNotNull(ViewType.valueOf("CUSTOMER_PAYMENTS"));
        assertNotNull(ViewType.valueOf("CUSTOMER_LEDGER"));
        assertNotNull(ViewType.valueOf("REPORTS"));
        assertNotNull(ViewType.valueOf("SETTINGS"));
        assertNotNull(ViewType.valueOf("COMMODITIES"));
        assertNotNull(ViewType.valueOf("EXPENSE_CATEGORIES"));
        assertNotNull(ViewType.valueOf("BACKUP_RESTORE"));
    }

    @Test
    @DisplayName("Dashboard view should be identified as dashboard")
    void testDashboardViewProperties() {
        ViewType dashboard = ViewType.DASHBOARD;
        assertTrue(dashboard.isDashboard());
        assertEquals("Dashboard", dashboard.getTitle());
        assertEquals("MAIN", dashboard.getCategory());
        assertNotNull(dashboard.getIconGlyph());
        assertFalse(dashboard.getIconGlyph().isBlank());
    }

    @Test
    @DisplayName("Placeholder modules should have non-empty metadata and feature checklists")
    void testPlaceholderModulesMetadata() {
        for (ViewType viewType : ViewType.values()) {
            assertNotNull(viewType.getId(), "View ID cannot be null");
            assertFalse(viewType.getId().isBlank(), "View ID cannot be blank");
            assertNotNull(viewType.getTitle(), "Title cannot be null for " + viewType);
            assertFalse(viewType.getTitle().isBlank(), "Title cannot be blank for " + viewType);
            assertNotNull(viewType.getSubtitle(), "Subtitle cannot be null for " + viewType);
            assertNotNull(viewType.getCategory(), "Category cannot be null for " + viewType);
            assertNotNull(viewType.getIconGlyph(), "Icon cannot be null for " + viewType);
            assertNotNull(viewType.getDescription(), "Description cannot be null for " + viewType);

            if (!viewType.isDashboard()) {
                List<String> features = viewType.getPlannedFeatures();
                assertNotNull(features, "Planned features list must not be null for " + viewType);
                assertFalse(features.isEmpty(), "Planned features list must not be empty for placeholder " + viewType);
                for (String feature : features) {
                    assertFalse(feature.isBlank(), "Feature string cannot be blank");
                }
            }
        }
    }
}

