package com.bajimandi.pjb.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Bilingual Commodity & Category Name Formatter Tests")
class BilingualNameFormatterTest {

    @Test
    @DisplayName("Should format English and Marathi names cleanly in brackets")
    void testFormatBothNames() {
        assertEquals("Brinjal (वांगे)", BilingualNameFormatter.format("Brinjal", "वांगे"));
        assertEquals("Gavrani (गावराणी)", BilingualNameFormatter.format("Gavrani", "गावराणी"));
        assertEquals("Bhatai - Small (भटाई - छोटे)", BilingualNameFormatter.format("Bhatai - Small", "भटाई - छोटे"));
    }

    @Test
    @DisplayName("Should trim whitespace and return English only when Marathi is null or blank")
    void testFormatEnglishOnlyOrBlank() {
        assertEquals("Tomato", BilingualNameFormatter.format("  Tomato  ", null));
        assertEquals("Tomato", BilingualNameFormatter.format("Tomato", "   "));
        assertEquals("Tomato (टोमॅटो)", BilingualNameFormatter.format("  Tomato ", " टोमॅटो "));
        assertEquals("", BilingualNameFormatter.format(null, null));
        assertEquals("वांगे", BilingualNameFormatter.format("", "वांगे"));
    }
}
