package com.dizma.matcher.util;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

/**
 * Utility class for parsing values from Excel cells
 */
public class ExcelCellParser {
    
    /**
     * Extract string value from a cell, handling different cell types
     */
    public static String getCellStringValue(Cell cell) {
        if (cell == null) return "";
        
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getDateCellValue().toString();
                } else {
                    // Check if it's a whole number to avoid .0 in strings
                    double numValue = cell.getNumericCellValue();
                    if (numValue == Math.floor(numValue)) {
                        yield String.valueOf((long) numValue);
                    } else {
                        yield String.valueOf(numValue);
                    }
                }
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try {
                    yield cell.getStringCellValue();
                } catch (Exception e) {
                    yield String.valueOf(cell.getNumericCellValue());
                }
            }
            default -> "";
        };
    }
    
    /**
     * Extract BigDecimal value from a cell
     */
    public static BigDecimal getCellBigDecimalValue(Cell cell) {
        if (cell == null) return null;
        
        try {
            return switch (cell.getCellType()) {
                case NUMERIC -> BigDecimal.valueOf(cell.getNumericCellValue());
                case STRING -> {
                    String strValue = cell.getStringCellValue()
                            .replace(",", ".")
                            .replaceAll("[^\\d.-]", "");
                    yield strValue.isEmpty() ? null : new BigDecimal(strValue);
                }
                case FORMULA -> {
                    try {
                        yield BigDecimal.valueOf(cell.getNumericCellValue());
                    } catch (Exception e) {
                        yield null;
                    }
                }
                default -> null;
            };
        } catch (NumberFormatException e) {
            return null;
        }
    }
    
    /**
     * Extract LocalDateTime from a cell
     */
    public static LocalDateTime getCellDateTimeValue(Cell cell) {
        if (cell == null) return null;
        
        if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            Date date = cell.getDateCellValue();
            return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
        } else if (cell.getCellType() == CellType.STRING) {
            // Try to parse string date
            String dateStr = cell.getStringCellValue();
            if (dateStr != null && !dateStr.trim().isEmpty()) {
                return DateParser.parseDateTimeSafe(dateStr);
            }
        }
        
        return null;
    }
    
    /**
     * Extract LocalDate from a cell
     */
    public static LocalDate getCellDateValue(Cell cell) {
        LocalDateTime dateTime = getCellDateTimeValue(cell);
        return dateTime != null ? dateTime.toLocalDate() : null;
    }
    
    /**
     * Extract Integer value from a cell
     */
    public static Integer getCellIntegerValue(Cell cell) {
        if (cell == null) return null;
        
        try {
            return switch (cell.getCellType()) {
                case NUMERIC -> (int) cell.getNumericCellValue();
                case STRING -> {
                    String strValue = cell.getStringCellValue().replaceAll("[^\\d-]", "");
                    yield strValue.isEmpty() ? null : Integer.parseInt(strValue);
                }
                default -> null;
            };
        } catch (NumberFormatException e) {
            return null;
        }
    }
    
    /**
     * Check if a cell is empty
     */
    public static boolean isCellEmpty(Cell cell) {
        if (cell == null) return true;
        
        if (cell.getCellType() == CellType.BLANK) return true;
        
        if (cell.getCellType() == CellType.STRING) {
            return cell.getStringCellValue().trim().isEmpty();
        }
        
        return false;
    }
} 