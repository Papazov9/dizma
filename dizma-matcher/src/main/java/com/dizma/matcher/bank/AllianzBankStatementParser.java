package com.dizma.matcher.bank;

import com.dizma.matcher.model.BankTransaction;
import com.dizma.matcher.util.ExcelCellParser;
import com.dizma.matcher.util.TerminalToStoreMapper;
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
 * Parser for Allianz bank statement files.
 * Handles the existing format with "Trn. date" header.
 */
@Component
@Slf4j
public class AllianzBankStatementParser implements BankStatementParser {

    @Override
    public boolean supports(List<String> headerRow) {
        if (headerRow == null || headerRow.isEmpty()) {
            return false;
        }
        
        // Check for Allianz specific headers
        for (String header : headerRow) {
            if (header != null && header.contains("Trn. date")) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<BankTransaction> parse(InputStream excelInputStream) throws Exception {
        log.info("Parsing bank statement file using Allianz parser");
        
        List<BankTransaction> transactions = new ArrayList<>();
        
        try (Workbook workbook = new XSSFWorkbook(excelInputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            
            // Find the header row (looking for "Trn. date")
            int headerRowNum = findHeaderRow(sheet);
            if (headerRowNum == -1) {
                throw new IllegalArgumentException("Could not find Allianz header row in bank statement file");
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
        
        log.info("Parsed {} transactions using Allianz parser", transactions.size());
        return transactions;
    }

    @Override
    public String getBankName() {
        return "Allianz";
    }

    private int findHeaderRow(Sheet sheet) {
        for (int i = 0; i <= sheet.getLastRowNum() && i < 20; i++) {
            Row row = sheet.getRow(i);
            if (row != null && row.getCell(0) != null) {
                String cellValue = ExcelCellParser.getCellStringValue(row.getCell(0));
                if (cellValue.contains("Trn. date")) {
                    return i;
                }
            }
        }
        return -1;
    }

    private BankTransaction parseBankTransaction(Row row) {
        try {
            // Bank statement columns based on Allianz header:
            // Trn. date | Reference No# | Amount | DtKt | Trn. Name | Beneficiary | Details of payment | Additional explanation | More
            Cell dateCell = row.getCell(0);
            if (dateCell == null) {
                return null;
            }

            LocalDateTime transactionDate = ExcelCellParser.getCellDateTimeValue(dateCell);
            if (transactionDate == null) {
                return null;
            }

            String referenceCode = ExcelCellParser.getCellStringValue(row.getCell(1));  // Reference No#
            BigDecimal amount = ExcelCellParser.getCellBigDecimalValue(row.getCell(2)); // Amount
            String type = ExcelCellParser.getCellStringValue(row.getCell(3));           // DtKt (should be "K" for credit)
            
            // Combine transaction name, beneficiary, and details of payment for description
            String trnName = ExcelCellParser.getCellStringValue(row.getCell(4));      // Trn. Name
            String beneficiary = ExcelCellParser.getCellStringValue(row.getCell(5));  // Beneficiary
            String details = ExcelCellParser.getCellStringValue(row.getCell(6));      // Details of payment
            String additionalExplanation = ExcelCellParser.getCellStringValue(row.getCell(7)); // Additional explanation
            String more = ExcelCellParser.getCellStringValue(row.getCell(8));         // More
            
            String description = String.format("%s %s %s %s %s", 
                    trnName, beneficiary, details, additionalExplanation, more).trim();

            if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                return null; // Skip negative or zero amounts
            }

            // Only process credit transactions (K) that are not fees
            if (!"K".equalsIgnoreCase(type) || isTransactionWithFee(description)) {
                return null;
            }

            // Extract invoice number from payment details (like "0001201645 4054370675")
            String invoiceNumber = extractInvoiceNumber(details);
            
            // Use TerminalToStoreMapper to get store location
            String storeLocation = TerminalToStoreMapper.getStoreFromDescription(description);

            return BankTransaction.builder()
                    .transactionDate(transactionDate)
                    .referenceCode(referenceCode)
                    .amount(amount)
                    .description(description)
                    .type(type)
                    .source("Allianz") // Set source to bank name
                    .posMatch(isPosTransaction(description))
                    .matched(false)
                    .storeLocation(storeLocation)
                    .invoiceNumber(invoiceNumber)
                    .build();

        } catch (Exception e) {
            log.error("Error parsing Allianz bank transaction row: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Extract invoice number from payment details
     * Payment details often contain invoice numbers like "0001201645 4054370675"
     */
    private String extractInvoiceNumber(String paymentDetails) {
        if (paymentDetails == null || paymentDetails.trim().isEmpty()) {
            return null;
        }
        
        // Look for patterns that match invoice numbers (typically 10 digits starting with zeros)
        String[] parts = paymentDetails.trim().split("\\s+");
        for (String part : parts) {
            // Check if this part looks like an invoice number (10 digits, may start with zeros)
            if (part.matches("\\d{10}")) {
                return part;
            }
        }
        
        return null;
    }

    private boolean isPosTransaction(String description) {
        return description != null && description.toUpperCase().contains("POS");
    }

    private boolean isTransactionWithFee(String description) {
        return description != null && (description.contains("Такса") || description.contains("такса"));
    }
} 