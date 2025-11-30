package com.dizma.matcher.bank;

import com.dizma.matcher.model.BankTransaction;
import com.dizma.matcher.util.ExcelCellParser;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Parser for Postbank statement files.
 * Header: Сметка, Валута на сметката, Вид на операцията, Тип, Контрагент, От/към сметка, Сума, Валута на операцията, Сума в BGN, Основание, Дата на обработка, Бордеро №, Дата на бордеро, Вальор, Салдо след операцията
 */
@Component
@Slf4j
public class PostbankStatementParser implements BankStatementParser {

    private static final List<String> POSTBANK_KEYWORDS = List.of(
        "Сметка", "Валута на сметката", "Вид на операцията", "Контрагент", "Основание"
    );

    @Override
    public boolean supports(List<String> headerRow) {
        if (headerRow == null || headerRow.isEmpty()) {
            return false;
        }
        
        // Check if at least 3 Postbank keywords are present
        long matchCount = headerRow.stream()
            .filter(header -> header != null)
            .filter(header -> POSTBANK_KEYWORDS.stream()
                .anyMatch(keyword -> header.contains(keyword)))
            .count();
        
        return matchCount >= 3;
    }

    @Override
    public List<BankTransaction> parse(InputStream excelInputStream) throws Exception {
        log.info("Parsing bank statement file using Postbank parser");
        
        List<BankTransaction> transactions = new ArrayList<>();
        
        try (Workbook workbook = new XSSFWorkbook(excelInputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            
            // Find the header row (looking for Postbank keywords)
            int headerRowNum = findHeaderRow(sheet);
            if (headerRowNum == -1) {
                throw new IllegalArgumentException("Could not find Postbank header row in bank statement file");
            }
            
            // Process data rows
            for (int i = headerRowNum + 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                try {
                    BankTransaction transaction = parseBankTransaction(row);
                    if (transaction != null) {
                        transactions.add(transaction);
                    }
                } catch (Exception e) {
                    log.warn("Error parsing row {}: {}", i + 1, e.getMessage());
                    // Continue processing other rows
                }
            }
        }
        
        log.info("Parsed {} transactions using Postbank parser", transactions.size());
        return transactions;
    }

    @Override
    public String getBankName() {
        return "Postbank";
    }

    private int findHeaderRow(Sheet sheet) {
        for (int i = 0; i <= Math.min(15, sheet.getLastRowNum()); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;
            
            List<String> rowCells = new ArrayList<>();
            for (int j = 0; j < 15; j++) { // Check first 15 columns
                Cell cell = row.getCell(j);
                if (cell != null) {
                    rowCells.add(ExcelCellParser.getCellStringValue(cell));
                }
            }
            
            if (supports(rowCells)) {
                return i;
            }
        }
        return -1;
    }

    private BankTransaction parseBankTransaction(Row row) {
        try {
            // Postbank columns based on header:
            // Сметка(0) | Валута на сметката(1) | Вид на операцията(2) | Тип(3) | Контрагент(4) | От/към сметка(5) | 
            // Сума(6) | Валута на операцията(7) | Сума в BGN(8) | Основание(9) | Дата на обработка(10) | 
            // Бордеро №(11) | Дата на бордеро(12) | Вальор(13) | Салдо след операцията(14)
            
            // Date from Дата на обработка (column 10) or Вальор (column 13)
            LocalDateTime transactionDate = null;
            Cell dateCell = row.getCell(10); // Дата на обработка
            if (dateCell != null) {
                transactionDate = ExcelCellParser.getCellDateTimeValue(dateCell);
            }
            
            // Fallback to Вальор if processing date is not available
            if (transactionDate == null) {
                dateCell = row.getCell(13); // Вальор
                if (dateCell != null) {
                    transactionDate = ExcelCellParser.getCellDateTimeValue(dateCell);
                }
            }
            
            if (transactionDate == null) {
                return null;
            }

            // Reference code from Бордеро № (column 11)
            String referenceCode = ExcelCellParser.getCellStringValue(row.getCell(11));
            
            // Amount from Сума в BGN (column 8) - this is in Bulgarian Lev
            BigDecimal amount = ExcelCellParser.getCellBigDecimalValue(row.getCell(8));
            
            // Transaction type from Тип (column 3) - looking for credit transactions
            String type = ExcelCellParser.getCellStringValue(row.getCell(3));
            String operationType = ExcelCellParser.getCellStringValue(row.getCell(2)); // Вид на операцията
            
            // Контрагент (column 4) and Основание (column 9) for description
            String contractor = ExcelCellParser.getCellStringValue(row.getCell(4));
            String reason = ExcelCellParser.getCellStringValue(row.getCell(9));
            String fromToAccount = ExcelCellParser.getCellStringValue(row.getCell(5));
            
            String description = String.format("%s %s %s", contractor, reason, fromToAccount).trim();

            if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                return null; // Skip negative or zero amounts
            }

            // Only process credit transactions (avoid fees and debits)
            if (isDebitTransaction(type, operationType) || isTransactionWithFee(description)) {
                return null;
            }

            // Extract invoice number from reason/description
            String invoiceNumber = extractInvoiceNumber(reason);
            
            // Try to extract store location from description
            String storeLocation = extractStoreLocation(description);

            return BankTransaction.builder()
                    .transactionDate(transactionDate)
                    .referenceCode(referenceCode)
                    .amount(amount)
                    .description(description)
                    .type("K") // Set as credit for consistency
                    .source("Postbank")
                    .posMatch(isPosTransaction(description))
                    .matched(false)
                    .storeLocation(storeLocation)
                    .invoiceNumber(invoiceNumber)
                    .build();

        } catch (Exception e) {
            log.error("Error parsing Postbank transaction row: {}", e.getMessage());
            return null;
        }
    }

    private boolean isDebitTransaction(String type, String operationType) {
        if (type != null) {
            String typeUpper = type.toUpperCase();
            // Skip obvious debit types
            if (typeUpper.contains("ДЕБИТ") || typeUpper.contains("DEBIT") || 
                typeUpper.contains("ТАКСА") || typeUpper.contains("FEE")) {
                return true;
            }
        }
        
        if (operationType != null) {
            String opTypeUpper = operationType.toUpperCase();
            // Skip debit operations
            if (opTypeUpper.contains("ДЕБИТИРАНЕ") || opTypeUpper.contains("ТАКСА")) {
                return true;
            }
        }
        
        return false;
    }

    private String extractInvoiceNumber(String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            return null;
        }
        
        // Look for patterns that match invoice numbers (typically 10 digits)
        String[] parts = reason.trim().split("\\s+");
        for (String part : parts) {
            if (part.matches("\\d{10}")) {
                return part;
            }
        }
        
        return null;
    }

    private String extractStoreLocation(String description) {
        if (description == null) {
            return null;
        }
        
        // Try to extract terminal ID or store name from description
        String descUpper = description.toUpperCase();
        
        // Look for store names or terminal patterns
        if (descUpper.contains("ЦЕНТЪР") || descUpper.contains("TSENTAR")) {
            return "Център за матраци";
        } else if (descUpper.contains("ТРАКИЯ") || descUpper.contains("TRAKIA")) {
            return "Магазин Тракия";
        } else if (descUpper.contains("КОМФОРТ") || descUpper.contains("KOMFORT")) {
            return "Дизма Комфорт 6 км";
        } else if (descUpper.contains("ГАЛЕРО") || descUpper.contains("GALERO")) {
            return "Галеро 6";
        } else if (descUpper.contains("НОРДИКС") || descUpper.contains("NORDIKS")) {
            return "Нордикс";
        } else if (descUpper.contains("ЧАЙКА") || descUpper.contains("CHAIKA")) {
            return "Чайка";
        } else if (descUpper.contains("СМОЛЯН") || descUpper.contains("SMOLYAN")) {
            return "Смолян";
        }
        
        return null; // Unknown store
    }

    private boolean isPosTransaction(String description) {
        return description != null && description.toUpperCase().contains("POS");
    }

    private boolean isTransactionWithFee(String description) {
        return description != null && (description.contains("Такса") || description.contains("такса") || 
                                     description.contains("ТАКСА") || description.contains("FEE"));
    }
} 