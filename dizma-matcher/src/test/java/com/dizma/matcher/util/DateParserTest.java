package com.dizma.matcher.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;

import static org.junit.jupiter.api.Assertions.*;

class DateParserTest {

    @Test
    void parseDate_shouldParseValidDates() {
        // Standard format dd.MM.yyyy
        assertEquals(LocalDate.of(2023, 4, 15), DateParser.parseDate("15.04.2023"));
        
        // Alternative formats
        assertEquals(LocalDate.of(2023, 4, 15), DateParser.parseDate("15-04-2023"));
        assertEquals(LocalDate.of(2023, 4, 15), DateParser.parseDate("15/04/2023"));
        assertEquals(LocalDate.of(2023, 4, 15), DateParser.parseDate("15 Apr 2023"));
        
        // ISO format
        assertEquals(LocalDate.of(2023, 4, 15), DateParser.parseDate("2023-04-15"));
        
        // Single digit day/month
        assertEquals(LocalDate.of(2023, 4, 5), DateParser.parseDate("5.4.2023"));
    }
    
    @Test
    void parseDate_shouldHandleNullAndEmpty() {
        assertNull(DateParser.parseDate(null));
        assertNull(DateParser.parseDate(""));
        assertNull(DateParser.parseDate("   "));
    }
    
    @Test
    void parseDate_shouldThrowExceptionForInvalidFormat() {
        assertThrows(IllegalArgumentException.class, () -> DateParser.parseDate("not-a-date"));
        assertThrows(IllegalArgumentException.class, () -> DateParser.parseDate("2023.13.45"));
    }
    
    @Test
    void parseDateSafe_shouldReturnNullForInvalidFormat() {
        assertNull(DateParser.parseDateSafe("not-a-date"));
        assertNull(DateParser.parseDateSafe("2023.13.45"));
    }
    
    @Test
    void parseDateTime_shouldParseValidDateTimes() {
        // Standard format with time
        assertEquals(
            LocalDateTime.of(2023, 4, 15, 13, 45, 30), 
            DateParser.parseDateTime("15.04.2023 13:45:30")
        );
        
        // ISO format with time
        assertEquals(
            LocalDateTime.of(2023, 4, 15, 13, 45, 30), 
            DateParser.parseDateTime("2023-04-15 13:45:30")
        );
        
        // ISO format with T separator
        assertEquals(
            LocalDateTime.of(2023, 4, 15, 13, 45, 30), 
            DateParser.parseDateTime("2023-04-15T13:45:30")
        );
    }
    
    @Test
    void parseDateTime_shouldParseSimpleDateAsStartOfDay() {
        // Just a date should be parsed as start of day
        assertEquals(
            LocalDateTime.of(2023, 4, 15, 0, 0, 0), 
            DateParser.parseDateTime("15.04.2023")
        );
    }
    
    @Test
    void parseDateTime_shouldHandleNullAndEmpty() {
        assertNull(DateParser.parseDateTime(null));
        assertNull(DateParser.parseDateTime(""));
        assertNull(DateParser.parseDateTime("   "));
    }
    
    @Test
    void parseDateTime_shouldThrowExceptionForInvalidFormat() {
        assertThrows(IllegalArgumentException.class, () -> DateParser.parseDateTime("not-a-datetime"));
    }
    
    @Test
    void parseDateTimeSafe_shouldReturnNullForInvalidFormat() {
        assertNull(DateParser.parseDateTimeSafe("not-a-datetime"));
    }
} 