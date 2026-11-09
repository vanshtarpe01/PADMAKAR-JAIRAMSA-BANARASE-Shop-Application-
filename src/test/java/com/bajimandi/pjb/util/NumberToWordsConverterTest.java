package com.bajimandi.pjb.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Number to Words Indian Currency Converter Tests")
class NumberToWordsConverterTest {

    @Test
    @DisplayName("Should convert zero to Zero Rupees Only")
    void testZero() {
        assertEquals("Zero Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(BigDecimal.ZERO));
        assertEquals("Zero Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("0.00")));
        assertEquals("Zero Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(null));
    }

    @Test
    @DisplayName("Should convert single digit rupees")
    void testSingleDigits() {
        assertEquals("One Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("1.00")));
        assertEquals("Five Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("5.00")));
        assertEquals("Nine Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("9.00")));
    }

    @Test
    @DisplayName("Should convert tens and teens")
    void testTeensAndTens() {
        assertEquals("Eleven Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("11.00")));
        assertEquals("Fourteen Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("14.00")));
        assertEquals("Twenty Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("20.00")));
        assertEquals("Ninety-Nine Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("99.00")));
    }

    @Test
    @DisplayName("Should convert hundreds, thousands, and lakhs")
    void testHundredsThousandsLakhs() {
        assertEquals("One Hundred Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("100.00")));
        assertEquals("One Thousand Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("1000.00")));
        assertEquals("Thirty-Four Thousand Five Hundred Rupees Only",
                NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("34500.00")));
        assertEquals("One Lakh Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("100000.00")));
        assertEquals("Twelve Lakh Thirty-Four Thousand Five Hundred Sixty-Seven Rupees Only",
                NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("1234567.00")));
    }

    @Test
    @DisplayName("Should convert crores and complex large sums")
    void testCrores() {
        assertEquals("One Crore Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("10000000.00")));
        assertEquals("Three Crore Forty-Five Lakh Sixty-Seven Thousand Eight Hundred Ninety Rupees Only",
                NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("34567890.00")));
    }

    @Test
    @DisplayName("Should convert paise amounts correctly")
    void testPaise() {
        assertEquals("Fifty Paise Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("0.50")));
        assertEquals("One Rupees and Fifty Paise Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("1.50")));
        assertEquals("Thirty-Four Thousand Five Hundred Rupees and Seventy-Five Paise Only",
                NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("34500.75")));
        assertEquals("Ninety-Nine Paise Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("0.99")));
    }

    @Test
    @DisplayName("Should handle negative numbers gracefully by prefixing Minus")
    void testNegative() {
        assertEquals("Minus Fifty Rupees Only", NumberToWordsConverter.convertToIndianCurrencyWords(new BigDecimal("-50.00")));
    }
}
