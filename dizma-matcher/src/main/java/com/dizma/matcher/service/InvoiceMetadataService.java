package com.dizma.matcher.service;

import com.dizma.matcher.model.InvoiceMetadata;
import com.dizma.matcher.model.InvoiceRecord;
import com.dizma.matcher.repository.InvoiceMetadataRepository;
import com.dizma.matcher.repository.InvoiceRecordRepository;
import com.dizma.matcher.util.DateParser;
import com.dizma.matcher.exception.InvalidFileException;
import com.dizma.matcher.util.ExcelCellParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceMetadataService {

    private final InvoiceMetadataRepository metadataRepository;
    private final InvoiceRecordRepository invoiceRecordRepository;
    private final FileValidationService fileValidationService;
    private final AuditService auditService;
    
    @Transactional
    public List<InvoiceMetadata> processMetadataFile(MultipartFile file) throws IOException {
        log.info("Processing metadata file: {}", file.getOriginalFilename());
        List<InvoiceMetadata> metadataList = new ArrayList<>();
        
        // Determine the file type and use the appropriate workbook class
        Workbook workbook;
        if (file.getOriginalFilename().endsWith(".xls")) {
            workbook = new HSSFWorkbook(file.getInputStream());
        } else if (file.getOriginalFilename().endsWith(".xlsx")) {
            workbook = new XSSFWorkbook(file.getInputStream());
        } else {
            throw new InvalidFileException("Unsupported file type: " + file.getOriginalFilename());
        }
        
        try (workbook) {
            Sheet sheet = workbook.getSheetAt(0);
            
            // Process all rows (metadata files don't have a standard header)
            for (int i = 0; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                try {

                    InvoiceMetadata metadata = parseMetadataRow(row, file.getOriginalFilename());
                    if (metadata != null) {
                        metadataList.add(metadata);
                    }
                } catch (Exception e) {
                    log.warn("Error parsing metadata row {}: {}", i + 1, e.getMessage());
                    // Continue processing other rows
                }
            }
        }
        
        if (metadataList.isEmpty()) {
            log.warn("No valid metadata found in file");
            return metadataList;
        }
        
        // Save metadata records individually to handle any potential data issues
        List<InvoiceMetadata> savedMetadata = new ArrayList<>();
        for (InvoiceMetadata metadata : metadataList) {
            try {
                InvoiceMetadata saved = metadataRepository.save(metadata);
                savedMetadata.add(saved);
            } catch (Exception e) {
                log.error("Failed to save metadata record for order {}: {}", 
                         metadata.getOrderNumber(), e.getMessage());
                // Continue with other records
            }
        }
        
        log.info("Saved {} out of {} metadata records", savedMetadata.size(), metadataList.size());
        
        // Enrich existing invoices with metadata
        enrichInvoicesWithMetadata(savedMetadata);
        
        return savedMetadata;
    }
    
    @Transactional
    public void enrichInvoicesWithMetadata(List<InvoiceMetadata> metadataList) {
        log.info("Enriching invoices with {} metadata records", metadataList.size());
        
        int enrichedCount = 0;
        for (InvoiceMetadata metadata : metadataList) {
            if (metadata.isProcessed()) {
                continue; // Skip already processed metadata
            }
            
            // Find invoices by order number - this is the correct linking approach
            List<InvoiceRecord> invoices = new ArrayList<>();
            
            if (metadata.getOrderNumber() != null && !metadata.getOrderNumber().isEmpty()) {
                invoices = invoiceRecordRepository.findByOrderNumber(metadata.getOrderNumber());
            }
            
            for (InvoiceRecord invoice : invoices) {
                if (!invoice.isHasMetadata()) {
                    // Enrich invoice with metadata
                    invoice.setOrderNumber(metadata.getOrderNumber());
                    invoice.setExpeditionNote(metadata.getExpeditionNote());
//                    invoice.setScenarioCode(metadata.getScenarioCode());
                    invoice.setHasMetadata(true);
                    
                    // ENHANCED: Update store location from metadata if available and more specific
                    if (metadata.getWarehouseName() != null && !metadata.getWarehouseName().isEmpty()) {
                        // If metadata has warehouse name, use it (it's more specific than invoice number ranges)
                        String metadataStoreLocation = normalizeStoreName(metadata.getWarehouseName());
                        if (!metadataStoreLocation.equals("UNKNOWN")) {
                            invoice.setStoreLocation(metadataStoreLocation);
                            log.debug("Updated store location from metadata: {} -> {}", 
                                    invoice.getInvoiceNumber(), metadataStoreLocation);
                        }
                    }
                    
                    // Link the metadata to the invoice
                    metadata.setInvoiceNumber(invoice.getInvoiceNumber());
                    
                    invoiceRecordRepository.save(invoice);
                    enrichedCount++;
                    
                    log.debug("Enriched invoice {} with order number: {}, store: {}", 
                            invoice.getInvoiceNumber(), 
                            metadata.getOrderNumber(), 
                            invoice.getStoreLocation());
                }
            }
            
            // Mark metadata as processed
            metadata.setProcessed(true);
            metadataRepository.save(metadata);
        }
        
        log.info("Enriched {} invoices with metadata", enrichedCount);
    }
    
    /**
     * Normalize store names from metadata to match our standard store names
     */
    private String normalizeStoreName(String metadataStoreName) {
        if (metadataStoreName == null || metadataStoreName.trim().isEmpty()) {
            return "UNKNOWN";
        }
        
        String normalized = metadataStoreName.trim();
        
        // Map common metadata store names to our standard names
        if (normalized.contains("Тракия")) {
            return "Магазин Тракия";
        } else if (normalized.contains("Комфорт")) {
            return "Дизма Комфорт 6 км";
        } else if (normalized.contains("Галеро")) {
            return "Галеро 6";
        } else if (normalized.contains("Нордикс")) {
            return "Нордикс";
        } else if (normalized.contains("Чайка")) {
            return "Чайка";
        } else if (normalized.contains("Смолян")) {
            return "Смолян";
        } else if (normalized.contains("Изток")) {
            return "Изток";
        } else if (normalized.contains("Хирурги")) {
            return "Хирурги";
        } else if (normalized.contains("централен склад")) {
            return "Магазин централен склад";
        } else if (normalized.contains("матраци")) {
            return "Център за матраци";
        }
        
        // If no mapping found, return the original name
        return normalized;
    }
    
    private InvoiceMetadata parseMetadataRow(Row row, String source) {
        try {
            // Metadata columns based on provided header:
            // Док.No | Док.дата | Дост.дата | Сума | TO % | Статус | Склад поръч. | Склад поръч. име | Контрагент | Наименование-контрагент | ...
            
            String orderNumber = getCellStringValue(row.getCell(0));      // Док.No (Order Number)
            if (orderNumber != null && "Док.No".equals(orderNumber.trim())) {
                return null;
            }
            BigDecimal amount = ExcelCellParser.getCellBigDecimalValue(row.getCell(3));// Сума
            String status = getCellStringValue(row.getCell(5));           // Статус
            String warehouseCode = getCellStringValue(row.getCell(6));    // Склад поръч.
            String warehouseName = getCellStringValue(row.getCell(7));    // Склад поръч. име
            String contractorCode = getCellStringValue(row.getCell(8));   // Контрагент
            String contractorName = getCellStringValue(row.getCell(9));   // Наименование-контрагент
            String notes = getCellStringValue(row.getCell(11));           // Забележка

            // Skip empty rows or header rows
            if (orderNumber.isEmpty() || orderNumber.toLowerCase().contains("док.no")) {
                return null;
            }
            
            // Try to detect if this is a header row
            if (orderNumber.toLowerCase().contains("док") || 
                orderNumber.toLowerCase().contains("no")) {
                return null;
            }
            
            // Truncate data to fit database column limits
            orderNumber = truncateString(orderNumber, 100);
            notes = truncateString(notes, 500);
            contractorName = truncateString(contractorName, 255);
            source = truncateString(source, 255);
            warehouseName = truncateString(warehouseName, 100);
            
            // FIXED: Keep order number and invoice number separate
            // The metadata is keyed by order number, invoice number will be linked later
            return InvoiceMetadata.builder()
                    .invoiceNumber(null)  // Will be set when linked to actual invoice
                    .orderNumber(orderNumber)
                    .expeditionNote(notes)
                    .status(status)
                    .amount(amount)
                    .contractorCode(contractorCode)
                    .clientName(contractorName)
                    .warehouseCode(warehouseCode)
                    .warehouseName(warehouseName)
                    .source(source)
                    .processed(false)
                    .build();
                    
        } catch (Exception e) {
            log.debug("Error parsing metadata row: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * Truncate string to fit database column limits
     */
    private String truncateString(String value, int maxLength) {
        if (value == null) return null;
        if (value.length() <= maxLength) return value;
        
        String truncated = value.substring(0, maxLength - 3) + "...";
        log.warn("Truncated long text from {} to {} characters", value.length(), maxLength);
        return truncated;
    }
    
    private String getCellStringValue(Cell cell) {
        if (cell == null) return "";
        
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getDateCellValue().toString();
                } else {
                    yield String.valueOf((long) cell.getNumericCellValue());
                }
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }
    
    /**
     * Find metadata for a specific invoice
     */
    public Optional<InvoiceMetadata> findByInvoiceNumber(String invoiceNumber) {
        return metadataRepository.findByInvoiceNumber(invoiceNumber);
    }
    
    /**
     * Get all unprocessed metadata
     */
    @Transactional(readOnly = true)
    public List<InvoiceMetadata> findUnprocessedMetadata() {
        return metadataRepository.findByProcessedFalse();
    }
    
    public int processAndValidateMetadataFile(MultipartFile metadataFile) {
        fileValidationService.validateFile(metadataFile, "metadata");
        try {
            List<InvoiceMetadata> metadata = processMetadataFile(metadataFile);
            int metadataProcessed = metadata.size();
            log.info("Processed {} metadata records", metadataProcessed);
            
            // Log file upload
            auditService.logFileUpload(metadataFile.getOriginalFilename(), "metadata", metadataProcessed);
            
            return metadataProcessed;
        } catch (IOException e) {
            log.error("Error processing metadata file: {}", e.getMessage(), e);
            throw new InvalidFileException("Failed to process metadata file: " + e.getMessage(), e);
        }
    }
} 