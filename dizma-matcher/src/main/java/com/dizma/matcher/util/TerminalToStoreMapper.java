package com.dizma.matcher.util;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.Map.entry;

/**
 * Utility class for mapping terminal IDs to store locations.
 */
public class TerminalToStoreMapper {

    private static final Map<String, String> TERMINAL_TO_STORE = Map.ofEntries(
        entry("93993842", "Център за матраци"),
        entry("93944402", "Магазин Тракия"),
        entry("93932250", "Дизма Комфорт 6 км"),
        entry("93914770", "Галеро 6"),
        entry("V5200031", "Онлайн Дизма Комфорт"),  // ⚠️ This may change soon
        entry("93993840", "Нордикс"),
        entry("93904035", "Чайка"),
        entry("93926054", "Смолян"),
        entry("93903511", "Магазин централен склад")
        // Store "Хирурги" (939 prefix or range 4000000000–4999999999) is deprecated
        // Store "Изток" has no POS terminal, ignore for now
    );
    
    // Pattern to match 8-digit terminal IDs
    private static final Pattern NUMERIC_TERMINAL_PATTERN = Pattern.compile("\\b(93\\d{6})\\b");
    
    // Pattern to match V-prefixed terminal IDs
    private static final Pattern V_TERMINAL_PATTERN = Pattern.compile("\\b(V\\d+)\\b");

    /**
     * Extracts a store location from a transaction description by finding a terminal ID.
     *
     * @param description The transaction description to analyze
     * @return The store location name, or "UNKNOWN" if no valid terminal ID found
     */
    public static String getStoreFromDescription(String description) {
        if (description == null || description.isEmpty()) {
            return "UNKNOWN";
        }
        
        // Try to find a numeric terminal ID
        Matcher numericMatcher = NUMERIC_TERMINAL_PATTERN.matcher(description);
        if (numericMatcher.find()) {
            String terminalId = numericMatcher.group(1);
            return TERMINAL_TO_STORE.getOrDefault(terminalId, "UNKNOWN");
        }
        
        // If not found, try to find a V-prefixed terminal ID
        Matcher vMatcher = V_TERMINAL_PATTERN.matcher(description);
        if (vMatcher.find()) {
            String terminalId = vMatcher.group(1);
            return TERMINAL_TO_STORE.getOrDefault(terminalId, "UNKNOWN");
        }
        
        // If TID or #TID# appears in the description, extract the closest numeric sequence
        if (description.contains("TID") || description.contains("#TID#")) {
            Pattern tidPattern = Pattern.compile("\\b(\\d{8})\\b");
            Matcher tidMatcher = tidPattern.matcher(description);
            if (tidMatcher.find()) {
                String terminalId = tidMatcher.group(1);
                return TERMINAL_TO_STORE.getOrDefault(terminalId, "UNKNOWN");
            }
        }
        
        return "UNKNOWN";
    }
} 