package com.dizma.matcher.util;

import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Slf4j
public class DateParser {
    private static final List<DateTimeFormatter> dateFormatters = new ArrayList<>();
    private static final List<DateTimeFormatter> dateTimeFormatters = new ArrayList<>();

    static {
        // Date formatters
        // Bulgarian/European formats (day first)
        dateFormatters.add(DateTimeFormatter.ofPattern("d.M.yyyy"));
        dateFormatters.add(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        dateFormatters.add(DateTimeFormatter.ofPattern("d/M/yyyy"));
        dateFormatters.add(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        // ISO formats and others
        dateFormatters.add(DateTimeFormatter.ofPattern("d-M-yyyy"));
        dateFormatters.add(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
        dateFormatters.add(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        dateFormatters.add(DateTimeFormatter.ofPattern("yyyy.MM.dd"));
        // Text month formats
        dateFormatters.add(DateTimeFormatter.ofPattern("d MMM yyyy"));
        dateFormatters.add(DateTimeFormatter.ofPattern("dd MMMM yyyy"));
        // Special formats specific to the provided Excel files
        dateFormatters.add(DateTimeFormatter.ofPattern("dd.MM.yy"));
        dateFormatters.add(DateTimeFormatter.ofPattern("d.MM.yy"));
        dateFormatters.add(DateTimeFormatter.ofPattern("dd/MM/yy"));
        dateFormatters.add(DateTimeFormatter.ofPattern("d/MM/yy"));
        
        // DateTime formatters with time components
        // Bulgarian/European formats
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("d.M.yyyy HH:mm:ss"));
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"));
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"));
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("dd.MM.yyyy H:mm"));
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("dd.MM.yy HH:mm:ss"));
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("dd.MM.yy HH:mm"));
        // ISO formats and others
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS"));
        // Slash formats 
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        dateTimeFormatters.add(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    /**
     * Parses a string into a LocalDate by trying multiple date formats
     * 
     * @param dateString the date string to parse
     * @return the parsed LocalDate
     * @throws IllegalArgumentException if the date cannot be parsed with any of the supported formats
     */
    public static LocalDate parseDate(String dateString) {
        if (dateString == null || dateString.trim().isEmpty()) {
            return null;
        }
        
        String trimmedDateString = dateString.trim();
        
        for (DateTimeFormatter formatter : dateFormatters) {
            try {
                return LocalDate.parse(trimmedDateString, formatter);
            } catch (DateTimeParseException e) {
                log.debug("Failed to parse date: {} with format: {}", trimmedDateString, formatter.toString());
            }
        }
        
        log.warn("Unable to parse date: {}", dateString);
        throw new IllegalArgumentException("Unable to parse date: " + dateString);
    }
    
    /**
     * Attempts to parse a date string into a LocalDate, but returns null instead of throwing an exception if parsing fails
     * 
     * @param dateString the date string to parse
     * @return the parsed LocalDate or null if parsing fails
     */
    public static LocalDate parseDateSafe(String dateString) {
        try {
            return parseDate(dateString);
        } catch (Exception e) {
            log.warn("Failed to parse date safely: {}", dateString);
            return null;
        }
    }
    
    /**
     * Parses a string into a LocalDateTime by trying multiple datetime formats
     * 
     * @param dateTimeString the datetime string to parse
     * @return the parsed LocalDateTime
     * @throws IllegalArgumentException if the datetime cannot be parsed with any of the supported formats
     */
    public static LocalDateTime parseDateTime(String dateTimeString) {
        if (dateTimeString == null || dateTimeString.trim().isEmpty()) {
            return null;
        }
        
        String trimmedDateTimeString = dateTimeString.trim();
        
        for (DateTimeFormatter formatter : dateTimeFormatters) {
            try {
                return LocalDateTime.parse(trimmedDateTimeString, formatter);
            } catch (DateTimeParseException e) {
                log.debug("Failed to parse datetime: {} with format: {}", trimmedDateTimeString, formatter.toString());
            }
        }
        
        // If we can't parse as a datetime, try parsing as a date and convert to datetime
        try {
            LocalDate date = parseDate(trimmedDateTimeString);
            return date != null ? date.atStartOfDay() : null;
        } catch (Exception e) {
            log.debug("Failed to parse as date after datetime parsing failed: {}", trimmedDateTimeString);
        }
        
        log.warn("Unable to parse datetime: {}", dateTimeString);
        throw new IllegalArgumentException("Unable to parse datetime: " + dateTimeString);
    }
    
    /**
     * Attempts to parse a datetime string into a LocalDateTime, but returns null instead of throwing an exception if parsing fails
     * 
     * @param dateTimeString the datetime string to parse
     * @return the parsed LocalDateTime or null if parsing fails
     */
    public static LocalDateTime parseDateTimeSafe(String dateTimeString) {
        try {
            return parseDateTime(dateTimeString);
        } catch (Exception e) {
            log.warn("Failed to parse datetime safely: {}", dateTimeString);
            return null;
        }
    }
} 