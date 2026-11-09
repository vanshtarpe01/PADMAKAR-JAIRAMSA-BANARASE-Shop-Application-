package com.bajimandi.pjb.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CurrencyFormatter Indian Rupee Number Formatting Tests")
class CurrencyFormatterTest {

    @Test
    @DisplayName("Null and zero values should be formatted as ₹ 0.00")
    void testZeroAndNullValues() {
        assertEquals("₹ 0.00", CurrencyFormatter.format((BigDecimal) null));
        assertEquals("₹ 0.00", CurrencyFormatter.format(BigDecimal.ZERO));
        assertEquals("₹ 0.00", CurrencyFormatter.format(0.0));
    }

    @Test
    @DisplayName("Positive amounts should follow Indian numbering system")
    void testIndianNumberingFormat() {
        assertEquals("₹ 500.00", CurrencyFormatter.format(new BigDecimal("500.00")));
        assertEquals("₹ 1,000.00", CurrencyFormatter.format(new BigDecimal("1000.00")));
        assertEquals("₹ 10,000.00", CurrencyFormatter.format(new BigDecimal("10000.00")));
        assertEquals("₹ 1,00,000.00", CurrencyFormatter.format(new BigDecimal("100000.00")));
        assertEquals("₹ 12,34,567.89", CurrencyFormatter.format(new BigDecimal("1234567.89")));
    }

    @Test
    @DisplayName("Negative amounts should prefix negative sign properly")
    void testNegativeAmounts() {
        assertEquals("-₹ 5,000.00", CurrencyFormatter.format(new BigDecimal("-5000.00")));
        assertEquals("-₹ 1,25,000.00", CurrencyFormatter.format(new BigDecimal("-125000.00")));
    }

    @Test
    @DisplayName("Compact formatting should round to integer without decimals")
    void testCompactFormat() {
        assertEquals("₹ 0", CurrencyFormatter.formatCompact(null));
        assertEquals("₹ 1,25,000", CurrencyFormatter.formatCompact(new BigDecimal("125000.40")));
        assertEquals("₹ 1,25,001", CurrencyFormatter.formatCompact(new BigDecimal("125000.80")));
    }
}

