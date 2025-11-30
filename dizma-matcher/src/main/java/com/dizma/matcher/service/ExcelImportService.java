package com.dizma.matcher.service;

import com.dizma.matcher.model.BankTransaction;
import com.dizma.matcher.model.InvoiceMetadata;
import com.dizma.matcher.model.InvoiceRecord;
import com.dizma.matcher.repository.BankTransactionRepository;
import com.dizma.matcher.repository.InvoiceRecordRepository;
import com.dizma.matcher.util.ExcelCellParser;
import com.dizma.matcher.util.StoreLocationMapper;
import com.dizma.matcher.util.TerminalToStoreMapper;
import com.dizma.matcher.bank.BankStatementParserDelegator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.dizma.matcher.exception.InvalidFileException;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExcelImportService {

    private final BankTransactionRepository bankTransactionRepository;
    private final InvoiceRecordRepository invoiceRecordRepository;
    
    @Autowired
    private FileValidationService fileValidationService;

    @Autowired
    private AuditService auditService;
    
    @Autowired
    private InvoiceMetadataService metadataService;
    
    @Autowired
    private BankStatementParserDelegator bankParserDelegator;
    
    @Transactional
    public List<BankTransaction> processBankStatementFile(MultipartFile file) throws IOException {
        log.info("Processing bank statement file: {}", file.getOriginalFilename());
        
        try {
            // Use the new multi-bank parser delegator for automatic format detection
            List<BankTransaction> transactions = bankParserDelegator.parse(file.getInputStream());
            
            // Set the source to the filename for tracking
            transactions.forEach(tx -> tx.setSource(file.getOriginalFilename()));
            
            if (transactions.isEmpty()) {
                log.warn("No valid transactions found in file");
                return transactions;
            }
            
            // Save all transactions in a single batch
            List<BankTransaction> savedTransactions = bankTransactionRepository.saveAll(transactions);
            log.info("Saved {} bank transactions from {} using multi-bank parser", 
                    savedTransactions.size(), file.getOriginalFilename());
            
            return savedTransactions;
            
        } catch (Exception e) {
            log.error("Error processing bank statement file using multi-bank parser: {}", e.getMessage(), e);
            // Fallback to legacy Allianz-only parsing for backward compatibility
            log.info("Attempting fallback to legacy Allianz parser for file: {}", file.getOriginalFilename());
            return processBankStatementFileLegacy(file);
        }
    }
    
    /**
     * Legacy bank processing method - kept for backward compatibility with old Allianz files
     * that might not be detected properly by the new parser framework
     */
    @Deprecated
    private List<BankTransaction> processBankStatementFileLegacy(MultipartFile file) throws IOException {
        log.info("Processing bank statement file using legacy Allianz parser: {}", file.getOriginalFilename());
        
        List<BankTransaction> transactions = new ArrayList<>();
        
        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            
            // Find the header row (looking for "Trn. date")
            int headerRowNum = -1;
            for (int i = 0; i <= sheet.getLastRowNum() && i < 20; i++) {
                Row row = sheet.getRow(i);
                if (row != null && row.getCell(0) != null) {
                    String cellValue = ExcelCellParser.getCellStringValue(row.getCell(0));
                    if (cellValue.contains("Trn. date")) {
                        headerRowNum = i;
                        break;
                    }
                }
            }
            
            if (headerRowNum == -1) {
                throw new IllegalArgumentException("Could not find header row in bank statement file");
            }
            
            // Process data rows
            for (int i = headerRowNum + 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                try {
                    BankTransaction transaction = parseBankTransaction(row, file.getOriginalFilename());
                    if (transaction != null) {
                        transactions.add(transaction);
                    }
                } catch (Exception e) {
                    log.warn("Error parsing row {}: {}", i + 1, e.getMessage());
                    // Continue processing other rows
                }
            }
        }
        
        if (transactions.isEmpty()) {
            log.warn("No valid transactions found in file using legacy parser");
            return transactions;
        }
        
        // Save all transactions in a single batch
        List<BankTransaction> savedTransactions = bankTransactionRepository.saveAll(transactions);
        log.info("Saved {} bank transactions using legacy parser", savedTransactions.size());
        
        return savedTransactions;
    }
    
    @Transactional
    public List<InvoiceRecord> processInvoiceReportFile(MultipartFile file) throws IOException {
        log.info("Processing invoice report file: {}", file.getOriginalFilename());
        
        List<InvoiceRecord> invoices = new ArrayList<>();
        
        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            
            // Find the header row (looking for "РМ")
            int headerRowNum = -1;
            for (int i = 0; i <= sheet.getLastRowNum() && i < 20; i++) {
                Row row = sheet.getRow(i);
                if (row != null && row.getCell(0) != null) {
                    String cellValue = ExcelCellParser.getCellStringValue(row.getCell(0));
                    if (cellValue.equals("РМ")) {
                        headerRowNum = i;
                        break;
                    }
                }
            }
            
            if (headerRowNum == -1) {
                throw new IllegalArgumentException("Could not find header row in invoice file");
            }
            
            // Process data rows
            for (int i = headerRowNum + 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                try {
                    InvoiceRecord invoice = parseInvoiceRecord(row);
                    if (invoice != null) {
                        invoices.add(invoice);
                    }
                } catch (Exception e) {
                    log.warn("Error parsing row {}: {}", i + 1, e.getMessage());
                    // Continue processing other rows
                }
            }
        }
        
        if (invoices.isEmpty()) {
            log.warn("No valid invoices found in file");
            return invoices;
        }
        
        // Save all invoices in a single batch
        List<InvoiceRecord> savedInvoices = invoiceRecordRepository.saveAll(invoices);
        log.info("Saved {} invoice records", savedInvoices.size());
        
        // CRITICAL FIX: Enrich newly saved invoices with ALL existing metadata
        enrichNewInvoicesWithAllMetadata(savedInvoices);
        
        return savedInvoices;
    }

    private BankTransaction parseBankTransaction(Row row, String source) {
        try {
            // Bank statement columns based on provided header:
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
                    .source(source)
                    .posMatch(isPosTransaction(description))
                    .matched(false)
                    .storeLocation(storeLocation)
                    .invoiceNumber(invoiceNumber) // Add the extracted invoice number
                    .build();

        } catch (Exception e) {
            log.error("Error parsing bank transaction row: {}", e.getMessage());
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

    private InvoiceRecord parseInvoiceRecord(Row row) {
        try {
            // NEW Invoice columns based on updated header:
            // РМ | ВД | Док.No | Док.дата | Сума | ВФ | Фактура No | Факт.дата | Сума | Вид плащане | Поръчка | ВО | Ордер No | Ордер дата | Сума | Текст - ордер | Контрагент - наименование | KASA_ID_KO | KASA_ID_RM | Каса - Код | Каса - наименование
            
            String rm = ExcelCellParser.getCellStringValue(row.getCell(0));  // РМ column
            if ("".equals(rm)) {
                return null;  // Skip empty rows
            }
            
            // Get ВД column (index 1) - Important for business logic classification
            String vd = ExcelCellParser.getCellStringValue(row.getCell(1));  // ВД (ЕБ or Ф)
            
            // Get invoice number from Фактура No column (index 6)
            String invoiceNumber = ExcelCellParser.getCellStringValue(row.getCell(6));
            if ("".equals(invoiceNumber)) {
                return null;
            }

            // Get invoice date from Факт.дата column (index 7)
            Cell invoiceDateCell = row.getCell(7);
            LocalDate invoiceDate = ExcelCellParser.getCellDateValue(invoiceDateCell);

            // Get amount from the invoice amount column (index 8)
            BigDecimal amount = ExcelCellParser.getCellBigDecimalValue(row.getCell(8));
            
            // Get payment type from Вид плащане column (index 9)
            String paymentType = ExcelCellParser.getCellStringValue(row.getCell(9));
            
            // Get order number from Поръчка column (index 10) - NEW: This is the key for metadata association
            String orderNumber = ExcelCellParser.getCellStringValue(row.getCell(10));
            
            // Get client name from Контрагент - наименование column (index 16)
            String clientName = ExcelCellParser.getCellStringValue(row.getCell(16));

            if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                return null; // Skip negative or zero amounts
            }

            // Use invoice number to determine store location
            String storeLocation = StoreLocationMapper.getStoreLocation(invoiceNumber);
            
            // NEW: Determine payment classification based on ВД column and presence of order number
            String paymentClassification = determinePaymentClassification(vd, orderNumber);
            
            // NEW: Set expedition note based on ВД column
            String expeditionNote = "ЕБ".equals(vd) ? "Expedition Note Present" : null;
            
            // NEW: Determine scenario code based on business rules
            String scenarioCode = determineScenarioCode(vd, orderNumber, paymentType);

            return InvoiceRecord.builder()
                    .invoiceNumber(invoiceNumber)
                    .amount(amount)
                    .clientName(clientName)
                    .storeLocation(storeLocation)
                    .invoiceDate(invoiceDate)
                    .orderNumber(orderNumber) // Now from Поръчка column
                    .expeditionNote(expeditionNote) // NEW: Based on ВД column
                    .scenarioCode(scenarioCode) // NEW: Business rule classification
                    .matched(false)
                    .hasMetadata(false) // Will be set to true when metadata is associated
                    .build();

        } catch (Exception e) {
            log.error("Error parsing invoice row: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * NEW: Determine payment classification based on ВД column and order presence
     * Business Rules:
     * - Prepayment (капаро): Фактура + Само поръчка + същата дата no ЕБ (ВД = Ф)
     * - Direct Sale: Фактура + Само ЕБ (only ЕБ) (ВД = ЕБ and no order)
     * - Final Payment: Фактура + Поръчка + ЕБ (ВД = ЕБ and has order)
     */
    private String determinePaymentClassification(String vd, String orderNumber) {
        boolean hasOrder = orderNumber != null && !orderNumber.trim().isEmpty();
        
        if ("Ф".equals(vd)) {
            // Invoice only (Ф) = Prepayment scenario
            return "PREPAYMENT";
        } else if ("ЕБ".equals(vd)) {
            if (hasOrder) {
                // Invoice + Order + Expedition Note = Final Payment
                return "FINAL_PAYMENT";
            } else {
                // Invoice + Only Expedition Note = Direct Sale
                return "DIRECT_SALE";
            }
        }
        
        return "UNKNOWN";
    }
    
    /**
     * NEW: Determine scenario code based on business classification
     * This is a simplified default - actual scenario codes should come from metadata
     */
    private String determineScenarioCode(String vd, String orderNumber, String paymentType) {
        String classification = determinePaymentClassification(vd, orderNumber);
        
        // Try to determine payment method from paymentType field
        boolean isCash = paymentType != null && paymentType.toLowerCase().contains("брой");
        boolean isCard = paymentType != null && paymentType.toLowerCase().contains("карта");
        boolean isBank = paymentType != null && (paymentType.toLowerCase().contains("превод") || 
                                                paymentType.toLowerCase().contains("нареждане"));
        
        switch (classification) {
            case "PREPAYMENT":
                // For prepayments, default to common scenarios
                if (isCash) return "C1"; // Cash prepayment
                if (isCard) return "C5"; // Card prepayment
                if (isBank) return "C3"; // Bank transfer prepayment
                return "C1"; // Default prepayment
                
            case "FINAL_PAYMENT":
                // For final payments, we'd need to know the first payment method
                // Default to C2 (card first + cash final) as example
                return "C2";
                
            case "DIRECT_SALE":
                // Direct sales based on payment method
                if (isCash) return "D1"; // 100% cash
                if (isCard) return "D2"; // 100% card
                if (isBank) return "D3"; // 100% bank transfer
                return "D1"; // Default direct sale
                
            default:
                return null;  // Unknown - let metadata provide the code
        }
    }

    private boolean isPosTransaction(String description) {
        return description != null && description.toUpperCase().contains("POS");
    }

    private boolean isTransactionWithFee(String description) {
        return description != null && (description.contains("Такса") || description.contains("такса"));
    }

    public int processAndValidateInvoiceFile(MultipartFile invoiceFile) {
        fileValidationService.validateFile(invoiceFile, "invoice");
        try {
            List<InvoiceRecord> invoices = processInvoiceReportFile(invoiceFile);
            int invoicesProcessed = invoices.size();
            log.info("Processed {} invoice records", invoicesProcessed);
            
            // Log file upload
            auditService.logFileUpload(invoiceFile.getOriginalFilename(), "invoice", invoicesProcessed);
            
            return invoicesProcessed;
        } catch (IOException e) {
            log.error("Error processing invoice file: {}", e.getMessage(), e);
            throw new InvalidFileException("Failed to process invoice file: " + e.getMessage(), e);
        }
    }

    public int processAndValidateBankFile(MultipartFile bankFile) {
        fileValidationService.validateFile(bankFile, "bank");
        try {
            List<BankTransaction> transactions = processBankStatementFile(bankFile);
            int bankTransactionsProcessed = transactions.size();
            log.info("Processed {} bank transactions", bankTransactionsProcessed);
            
            // Log file upload
            auditService.logFileUpload(bankFile.getOriginalFilename(), "bank", bankTransactionsProcessed);
            
            return bankTransactionsProcessed;
        } catch (IOException e) {
            log.error("Error processing bank file: {}", e.getMessage(), e);
            throw new InvalidFileException("Failed to process bank file: " + e.getMessage(), e);
        }
    }
    
    /**
     * CRITICAL FIX: Enrich newly created invoices with ALL existing metadata from database
     */
    private void enrichNewInvoicesWithAllMetadata(List<InvoiceRecord> newInvoices) {
        log.info("Enriching {} new invoices with existing metadata", newInvoices.size());
        
        // Get all unprocessed metadata from database
        List<InvoiceMetadata> allMetadata = metadataService.findUnprocessedMetadata();
        
        if (!allMetadata.isEmpty()) {
            log.info("Found {} unprocessed metadata records to apply", allMetadata.size());
            metadataService.enrichInvoicesWithMetadata(allMetadata);
        } else {
            log.info("No unprocessed metadata found in database");
        }
    }
}