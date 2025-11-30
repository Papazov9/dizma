package com.dizma.matcher.util;

import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Utility class for mapping invoice numbers to store locations.
 */
public class StoreLocationMapper {

    private static final NavigableMap<Long, String> INVOICE_RANGE_MAP = new TreeMap<>();

    static {
        // Initialize the mapping of invoice number ranges to store locations
        INVOICE_RANGE_MAP.put(1100000L, "Център за матраци");     // 0001100000-0001199999
        INVOICE_RANGE_MAP.put(1200000L, "Магазин Тракия");        // 0001200000-0001299999
        INVOICE_RANGE_MAP.put(1000002290L, "Дизма Комфорт 6 км"); // 1000002290-1999999999
        INVOICE_RANGE_MAP.put(2000000166L, "Галеро 6");           // 2000000166-2999999999
        INVOICE_RANGE_MAP.put(3000000023L, "Онлайн Дизма Комфорт"); // 3000000023-3999999999
        INVOICE_RANGE_MAP.put(4000000000L, "Хирурги");            // 4000000000-4999999999
        INVOICE_RANGE_MAP.put(5000000000L, "Нордикс");            // 5000000000-5999999999
        INVOICE_RANGE_MAP.put(6000000000L, "Чайка");              // 6000000000-6999999999
        INVOICE_RANGE_MAP.put(7000000000L, "Смолян");             // 7000000000-7999999999
        INVOICE_RANGE_MAP.put(8000000000L, "Магазин централен склад"); // 8000000000-8999999999
        INVOICE_RANGE_MAP.put(9000000000L, "Изток");              // 9000000000-9999999999
    }

    /**
     * Maps an invoice number to its corresponding store location.
     *
     * @param invoiceNumber the invoice number as a string
     * @return the store location name, or null if no mapping found
     */
    public static String getStoreLocation(String invoiceNumber) {
        if (invoiceNumber == null || invoiceNumber.trim().isEmpty()) {
            return null;
        }

        try {
            // Remove any non-digit characters and parse to long
            String cleanedNumber = invoiceNumber.replaceAll("[^0-9]", "");
            long number = Long.parseLong(cleanedNumber);

            // Find the appropriate range
            Long floorKey = INVOICE_RANGE_MAP.floorKey(number);
            if (floorKey == null) {
                return null;
            }

            // Check for specific ranges
            if (floorKey == 1100000L && number < 1200000L) {
                return INVOICE_RANGE_MAP.get(floorKey);
            } else if (floorKey == 1200000L && number < 1300000L) {
                return INVOICE_RANGE_MAP.get(floorKey);
            } else if (floorKey == 1000002290L && number < 2000000000L) {
                return INVOICE_RANGE_MAP.get(floorKey);
            } else if (floorKey == 2000000166L && number < 3000000000L) {
                return INVOICE_RANGE_MAP.get(floorKey);
            } else if (floorKey == 3000000023L && number < 4000000000L) {
                return INVOICE_RANGE_MAP.get(floorKey);
            } else if (floorKey >= 4000000000L && floorKey <= 9000000000L) {
                // Handle the remaining ranges (4-9 billion) which follow a simple pattern
                long rangeStart = (floorKey / 1000000000L) * 1000000000L;
                long rangeEnd = rangeStart + 999999999L;
                
                if (number >= rangeStart && number <= rangeEnd) {
                    return INVOICE_RANGE_MAP.get(floorKey);
                }
            }

            return null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
} 