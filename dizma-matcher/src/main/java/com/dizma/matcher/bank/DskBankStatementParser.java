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
 * Parser for DSK bank statement files.
 * Header: Дата, Основание, Наредител/Получател, Номер сметка на наредителя / получателя, Вид на трансакцията, Свързваща референция, Валутен курс, Сума във валутата на превода, Дебит BGN, Кредит BGN
 */
@Component
@Slf4j
public class DskBankStatementParser implements BankStatementParser {

    private static final List<String> DSK_KEYWORDS = List.of(
        "Дата", "Основание", "Наредител/Получател", "Вид на трансакцията", "Дебит BGN", "Кредит BGN"
    );

    @Override
    public boolean supports(List<String> headerRow) {
        if (headerRow == null || headerRow.isEmpty()) {
            return false;
        }
        
        // Check if at least 3 DSK keywords are present
        long matchCount = headerRow.stream()
            .filter(header -> header != null)
            .filter(header -> DSK_KEYWORDS.stream()
                .anyMatch(keyword -> header.contains(keyword)))
            .count();
        
        return matchCount >= 3;
    }

    @Override
    public List<BankTransaction> parse(InputStream excelInputStream) throws Exception {
        log.info("Parsing bank statement file using DSK parser");
        
        List<BankTransaction> transactions = new ArrayList<>();
        
        try (Workbook workbook = new XSSFWorkbook(excelInputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            
            // Find the header row (looking for DSK keywords)
            int headerRowNum = findHeaderRow(sheet);
            if (headerRowNum == -1) {
                throw new IllegalArgumentException("Could not find DSK header row in bank statement file");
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
        
        log.info("Parsed {} transactions using DSK parser", transactions.size());
        return transactions;
    }

    @Override
    public String getBankName() {
        return "DSK";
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
            // DSK columns based on header:
            // Дата(0) | Основание(1) | Наредител/Получател(2) | Номер сметка на наредителя / получателя(3) | 
            // Вид на трансакцията(4) | Свързваща референция(5) | Валутен курс(6) | Сума във валутата на превода(7) | 
            // Дебит BGN(8) | Кредит BGN(9)
            
            // Date from Дата (column 0)
            Cell dateCell = row.getCell(0);
            if (dateCell == null) {
                return null;
            }
            
            LocalDateTime transactionDate = ExcelCellParser.getCellDateTimeValue(dateCell);
            if (transactionDate == null) {
                return null;
            }

            // Reference code from Свързваща референция (column 5)
            String referenceCode = ExcelCellParser.getCellStringValue(row.getCell(5));
            
            // Check credit amount first (column 9), then debit (column 8)
            BigDecimal creditAmount = ExcelCellParser.getCellBigDecimalValue(row.getCell(9)); // Кредит BGN
            BigDecimal debitAmount = ExcelCellParser.getCellBigDecimalValue(row.getCell(8));  // Дебит BGN
            
            BigDecimal amount;
            String type;
            
            // We only want credit transactions (incoming money)
            if (creditAmount != null && creditAmount.compareTo(BigDecimal.ZERO) > 0) {
                amount = creditAmount;
                type = "K"; // Credit
            } else {
                return null; // Skip debit transactions
            }
            
            // Get transaction details
            String reason = ExcelCellParser.getCellStringValue(row.getCell(1));          // Основание
            String contractor = ExcelCellParser.getCellStringValue(row.getCell(2));      // Наредител/Получател
            String transactionType = ExcelCellParser.getCellStringValue(row.getCell(4)); // Вид на трансакцията
            String accountNumber = ExcelCellParser.getCellStringValue(row.getCell(3));   // Номер сметка
            
            String description = String.format("%s %s %s %s", contractor, reason, transactionType, accountNumber).trim();

            // Skip fees and unwanted transactions
            if (isTransactionWithFee(description) || isUnwantedTransaction(transactionType)) {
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
                    .type(type)
                    .source("DSK")
                    .posMatch(isPosTransaction(description))
                    .matched(false)
                    .storeLocation(storeLocation)
                    .invoiceNumber(invoiceNumber)
                    .build();

        } catch (Exception e) {
            log.error("Error parsing DSK transaction row: {}", e.getMessage());
            return null;
        }
    }

    private boolean isUnwantedTransaction(String transactionType) {
        if (transactionType != null) {
            String typeUpper = transactionType.toUpperCase();
            // Skip fees, charges, and administrative transactions
            if (typeUpper.contains("ТАКСА") || typeUpper.contains("FEE") || 
                typeUpper.contains("ЛИХВА") || typeUpper.contains("INTEREST") ||
                typeUpper.contains("АДМИН") || typeUpper.contains("ADMIN")) {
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