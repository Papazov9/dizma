package com.dizma.matcher.controller;

import com.dizma.matcher.exception.InvalidFileException;
import com.dizma.matcher.model.BankTransaction;
import com.dizma.matcher.model.InvoiceMetadata;
import com.dizma.matcher.model.InvoiceRecord;
import com.dizma.matcher.repository.BankTransactionRepository;
import com.dizma.matcher.service.AuditService;
import com.dizma.matcher.service.BusinessMatchingService;
import com.dizma.matcher.service.ExcelImportService;
import com.dizma.matcher.service.FileValidationService;
import com.dizma.matcher.service.InvoiceMetadataService;
import com.dizma.matcher.service.PaymentGroupService;
import com.dizma.matcher.bank.BankStatementParserDelegator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin
public class UnifiedUploadController {

    private final ExcelImportService excelImportService;
    private final InvoiceMetadataService metadataService;
    private final BusinessMatchingService matchingService;
    private final PaymentGroupService paymentGroupService;
    private final FileValidationService fileValidationService;
    private final AuditService auditService;
    private final BankStatementParserDelegator bankParserDelegator;
    private final BankTransactionRepository bankTransactionRepository;
    
    /**
     * Unified endpoint for uploading bank statements, invoice files, and metadata at once
     * 
     * @param bankFile The Excel file with bank transactions
     * @param invoiceFile The Excel file with invoice records
     * @param metadataFile The Excel file with invoice metadata
     * @return Response with processing result
     */
    @PostMapping("/upload")
    public ResponseEntity<?> uploadFiles(
            @RequestParam(value = "bankFile", required = false) MultipartFile bankFile,
            @RequestParam(value = "invoiceFile", required = false) MultipartFile invoiceFile,
            @RequestParam(value = "metadataFile", required = false) MultipartFile metadataFile) {
        
        Map<String, Object> response = new HashMap<>();
        int bankTransactionsProcessed = 0;
        int invoicesProcessed = 0;
        int metadataProcessed = 0;
        
        // Step 1: Process metadata file first (if provided) to enrich invoices
        if (metadataFile != null && !metadataFile.isEmpty()) {
            metadataProcessed = metadataService.processAndValidateMetadataFile(metadataFile);
            response.put("metadataProcessed", metadataProcessed);
        }
        
        // Step 2: Process invoice file if provided
        if (invoiceFile != null && !invoiceFile.isEmpty()) {
            invoicesProcessed = excelImportService.processAndValidateInvoiceFile(invoiceFile);
            response.put("invoicesProcessed", invoicesProcessed);
        }
        
        // Step 3: Process bank file if provided
        if (bankFile != null && !bankFile.isEmpty()) {
            bankTransactionsProcessed = excelImportService.processAndValidateBankFile(bankFile);
            response.put("bankTransactionsProcessed", bankTransactionsProcessed);
        }
        
        // Step 4: Trigger business matching process if any files were processed
        if (bankTransactionsProcessed > 0 || invoicesProcessed > 0 || metadataProcessed > 0) {
            matchingService.performEnhancedMatching();
            
            // Add matching statistics
            response.put("unmatchedTransactions", matchingService.getUnmatchedTransactions().size());
            response.put("unmatchedInvoices", matchingService.getUnmatchedInvoiceRecords().size());
            
            // Add payment group summary
            response.put("paymentGroups", paymentGroupService.getPaymentGroupsSummary());
            
            response.put("message", "Files processed and matching completed successfully");
            
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.badRequest().body(Map.of("error", "No valid files were provided"));
        }
    }
    
    /**
     * Endpoint for uploading a single file with type parameter
     */
    @PostMapping("/upload/single")
    public ResponseEntity<?> uploadSingleFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("fileType") String fileType) {
        
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "File cannot be empty"));
        }
        
        // Validate file first
        fileValidationService.validateFile(file, fileType);
        
        Map<String, Object> response = new HashMap<>();
        
        switch (fileType.toLowerCase()) {
            case "bank":
                try {
                    List<BankTransaction> transactions = excelImportService.processBankStatementFile(file);
                    response.put("bankTransactionsProcessed", transactions.size());
                    auditService.logFileUpload(file.getOriginalFilename(), "bank", transactions.size());
                } catch (IOException e) {
                    log.error("Error processing bank file: {}", e.getMessage(), e);
                    throw new InvalidFileException("Failed to process bank file: " + e.getMessage(), e);
                }
                break;
                
            case "invoice":
                try {
                    List<InvoiceRecord> invoices = excelImportService.processInvoiceReportFile(file);
                    response.put("invoicesProcessed", invoices.size());
                    auditService.logFileUpload(file.getOriginalFilename(), "invoice", invoices.size());
                } catch (IOException e) {
                    log.error("Error processing invoice file: {}", e.getMessage(), e);
                    throw new InvalidFileException("Failed to process invoice file: " + e.getMessage(), e);
                }
                break;
                
            case "metadata":
                try {
                    List<InvoiceMetadata> metadata = metadataService.processMetadataFile(file);
                    response.put("metadataProcessed", metadata.size());
                    auditService.logFileUpload(file.getOriginalFilename(), "metadata", metadata.size());
                } catch (IOException e) {
                    log.error("Error processing metadata file: {}", e.getMessage(), e);
                    throw new InvalidFileException("Failed to process metadata file: " + e.getMessage(), e);
                }
                break;
                
            default:
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid file type. Must be 'bank', 'invoice', or 'metadata'"));
        }
        
        // Don't automatically run matching for single file uploads
        response.put("message", "File processed successfully");
        return ResponseEntity.ok(response);
    }
    
    /**
     * Debug endpoint to check the current state of unmatched records
     */
    @GetMapping("/debug/unmatched")
    public ResponseEntity<?> getUnmatchedRecords() {
        Map<String, Object> debug = new HashMap<>();
        
        List<BankTransaction> unmatchedTransactions = matchingService.getUnmatchedTransactions();
        List<InvoiceRecord> unmatchedInvoices = matchingService.getUnmatchedInvoiceRecords();
        
        debug.put("unmatchedTransactionsCount", unmatchedTransactions.size());
        debug.put("unmatchedInvoicesCount", unmatchedInvoices.size());
        
        // Sample data for debugging
        if (!unmatchedTransactions.isEmpty()) {
            BankTransaction sample = unmatchedTransactions.get(0);
            Map<String, Object> sampleTx = new HashMap<>();
            sampleTx.put("id", sample.getId());
            sampleTx.put("amount", sample.getAmount());
            sampleTx.put("date", sample.getTransactionDate());
            sampleTx.put("invoiceNumber", sample.getInvoiceNumber());
            sampleTx.put("description", sample.getDescription());
            sampleTx.put("type", sample.getType());
            debug.put("sampleTransaction", sampleTx);
        }
        
        if (!unmatchedInvoices.isEmpty()) {
            InvoiceRecord sample = unmatchedInvoices.get(0);
            Map<String, Object> sampleInv = new HashMap<>();
            sampleInv.put("id", sample.getId());
            sampleInv.put("invoiceNumber", sample.getInvoiceNumber());
            sampleInv.put("amount", sample.getAmount());
            sampleInv.put("date", sample.getInvoiceDate());
            sampleInv.put("orderNumber", sample.getOrderNumber());
            sampleInv.put("hasMetadata", sample.isHasMetadata());
            sampleInv.put("clientName", sample.getClientName());
            debug.put("sampleInvoice", sampleInv);
        }
        
        return ResponseEntity.ok(debug);
    }
    
    /**
     * Bank-only upload endpoint for uploading multiple bank files with automatic format detection
     * 
     * @param bankFiles List of bank statement files from different banks
     * @return Response with processing result and matching statistics
     */
    @PostMapping("/upload/bank-only")
    public ResponseEntity<?> uploadBankOnly(@RequestParam("bankFiles") List<MultipartFile> bankFiles) {
        
        if (bankFiles == null || bankFiles.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No bank files provided"));
        }
        
        List<BankTransaction> allTransactions = new ArrayList<>();
        Map<String, Object> response = new HashMap<>();
        Map<String, Integer> bankCounts = new HashMap<>();
        
        for (MultipartFile file : bankFiles) {
            if (file.isEmpty()) {
                log.warn("Skipping empty file: {}", file.getOriginalFilename());
                continue;
            }
            
            try {
                log.info("Processing bank file: {}", file.getOriginalFilename());
                
                // Use the parser delegator to auto-detect format and parse
                List<BankTransaction> transactions = bankParserDelegator.parse(file.getInputStream());
                
                // Set the source to the original filename for tracking
                transactions.forEach(tx -> tx.setSource(file.getOriginalFilename()));
                
                allTransactions.addAll(transactions);
                
                // Track per-bank statistics
                String bankName = "Unknown";
                if (!transactions.isEmpty()) {
                    // Get bank name from the first transaction's source or try to determine from filename
                    bankName = determineBankFromTransactions(transactions, file.getOriginalFilename());
                }
                bankCounts.put(bankName, bankCounts.getOrDefault(bankName, 0) + transactions.size());
                
                log.info("Processed {} transactions from {} ({})", transactions.size(), file.getOriginalFilename(), bankName);
                
                // Log file upload
                auditService.logFileUpload(file.getOriginalFilename(), "bank", transactions.size());
                
            } catch (Exception e) {
                log.error("Error processing bank file {}: {}", file.getOriginalFilename(), e.getMessage(), e);
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "Failed to process file: " + file.getOriginalFilename() + ". " + e.getMessage()
                ));
            }
        }
        
        if (allTransactions.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No valid transactions found in any of the provided files"));
        }
        
        // Save all transactions in batch
        List<BankTransaction> savedTransactions = bankTransactionRepository.saveAll(allTransactions);
        log.info("Saved {} bank transactions to database", savedTransactions.size());
        
        // Attempt to match newly uploaded transactions with existing unmatched invoices
        try {
            matchingService.performEnhancedMatching();
            log.info("Completed matching process for newly uploaded bank transactions");
        } catch (Exception e) {
            log.warn("Error during matching process: {}", e.getMessage(), e);
            // Continue with response even if matching fails
        }
        
        // Prepare response
        response.put("totalTransactionsUploaded", savedTransactions.size());
        response.put("filesProcessed", bankFiles.size());
        response.put("bankBreakdown", bankCounts);
        response.put("unmatchedTransactions", matchingService.getUnmatchedTransactions().size());
        response.put("unmatchedInvoices", matchingService.getUnmatchedInvoiceRecords().size());
        response.put("message", "Bank files processed and matching completed successfully");
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * Helper method to determine bank name from transactions or filename
     */
    private String determineBankFromTransactions(List<BankTransaction> transactions, String filename) {
        // Try to get bank name from first transaction if it has a specific source
        if (!transactions.isEmpty() && transactions.get(0).getSource() != null) {
            String source = transactions.get(0).getSource();
            if (!source.equals(filename) && (source.equals("Allianz") || source.equals("Postbank") || source.equals("DSK"))) {
                return source;
            }
        }
        
        // Fallback to filename analysis
        String filenameLower = filename.toLowerCase();
        if (filenameLower.contains("allianz") || filenameLower.contains("alians")) {
            return "Allianz";
        } else if (filenameLower.contains("postbank") || filenameLower.contains("пощенска")) {
            return "Postbank";
        } else if (filenameLower.contains("dsk") || filenameLower.contains("дск")) {
            return "DSK";
        }
        
        return "Unknown";
    }

    /**
     * Debug endpoint to manually trigger business matching
     */
    @PostMapping("/debug/match")
    public ResponseEntity<?> triggerMatching() {
        matchingService.performEnhancedMatching();
        
        Map<String, Object> result = new HashMap<>();
        result.put("message", "Matching process completed");
        result.put("unmatchedTransactions", matchingService.getUnmatchedTransactions().size());
        result.put("unmatchedInvoices", matchingService.getUnmatchedInvoiceRecords().size());
        result.put("paymentGroups", paymentGroupService.getPaymentGroupsSummary());
        
        return ResponseEntity.ok(result);
    }
} 