package com.dizma.matcher.controller;

import com.dizma.matcher.model.BankTransaction;
import com.dizma.matcher.model.InvoiceRecord;
import com.dizma.matcher.model.PaymentClassification;
import com.dizma.matcher.model.PaymentGroup;
import com.dizma.matcher.repository.BankTransactionRepository;
import com.dizma.matcher.repository.InvoiceRecordRepository;
import com.dizma.matcher.repository.PaymentGroupRepository;
import com.dizma.matcher.service.AuditService;
import com.dizma.matcher.service.BusinessMatchingService;
import com.dizma.matcher.service.PaymentGroupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller for generating reports and data exports
 */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@CrossOrigin
@Slf4j
public class ReportController {

    private final BusinessMatchingService matchingService;
    private final PaymentGroupService paymentGroupService;
    private final BankTransactionRepository bankTransactionRepository;
    private final InvoiceRecordRepository invoiceRecordRepository;
    private final PaymentGroupRepository paymentGroupRepository;
    private final AuditService auditService;

    /**
     * Get summary statistics for dashboard display
     */
    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummaryStats() {
        log.info("Generating summary statistics");
        
        Map<String, Object> summary = new HashMap<>();
        
        // Get payment group statistics
        summary.putAll(paymentGroupService.getPaymentGroupsSummary());
        
        // Add unmatched record counts
        summary.put("unmatchedTransactions", matchingService.getUnmatchedTransactions().size());
        summary.put("unmatchedInvoices", matchingService.getUnmatchedInvoiceRecords().size());
        
        // Add classification counts by type
        int directSales = paymentGroupService.getPaymentGroupsByClassification(PaymentClassification.DIRECT_SALE).size();
        int prepayments = paymentGroupService.getPaymentGroupsByClassification(PaymentClassification.PREPAYMENT).size();
        int finalPayments = paymentGroupService.getPaymentGroupsByClassification(PaymentClassification.FINAL_PAYMENT).size();
        
        Map<String, Object> classificationCounts = new HashMap<>();
        classificationCounts.put("DIRECT_SALE", directSales);
        classificationCounts.put("PREPAYMENT", prepayments);
        classificationCounts.put("FINAL_PAYMENT", finalPayments);
        summary.put("classificationCounts", classificationCounts);
        
        return ResponseEntity.ok(summary);
    }
    
    /**
     * Export all payment groups to Excel
     */
    @GetMapping("/export/payment-groups")
    public ResponseEntity<byte[]> exportPaymentGroups() throws IOException {
        log.info("Exporting payment groups to Excel");
        
        // Create workbook and sheet
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Payment Groups");
        
        // Create header row
        Row headerRow = sheet.createRow(0);
        String[] groupHeaders = {"ID", "Classification", "Scenario Code", "Client Name", "Total Amount", 
                            "Store Location", "Created At", "Confidence Score", "Transaction Count", "Invoice Count"};
        
        for (int i = 0; i < groupHeaders.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(groupHeaders[i]);
            
            // Apply header style
            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            headerStyle.setFont(font);
            cell.setCellStyle(headerStyle);
        }
        
        // Add data rows
        var paymentGroups = paymentGroupService.getAllPaymentGroups();
        int rowNum = 1;
        
        for (var group : paymentGroups) {
            Row row = sheet.createRow(rowNum++);
            
            row.createCell(0).setCellValue(group.getId());
            row.createCell(1).setCellValue(group.getClassification() != null ? group.getClassification().toString() : "");
            row.createCell(2).setCellValue(group.getScenarioCode() != null ? group.getScenarioCode() : "");
            row.createCell(3).setCellValue(group.getClientName() != null ? group.getClientName() : "");
            row.createCell(4).setCellValue(group.getTotalAmount() != null ? group.getTotalAmount().doubleValue() : 0.0);
            
            // Determine store location from transactions/invoices
            String storeLocation = "UNKNOWN";
            if (group.getTransactions() != null && !group.getTransactions().isEmpty()) {
                var transaction = group.getTransactions().get(0);
                if (transaction.getStoreLocation() != null && !transaction.getStoreLocation().isEmpty()) {
                    storeLocation = transaction.getStoreLocation();
                }
            }
            row.createCell(5).setCellValue(storeLocation);
            
            row.createCell(6).setCellValue(group.getCreatedAt() != null ? 
                    group.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : "");
            row.createCell(7).setCellValue(group.getConfidenceScore() != null ? group.getConfidenceScore() : 0.0);
            row.createCell(8).setCellValue(group.getTransactions() != null ? group.getTransactions().size() : 0);
            row.createCell(9).setCellValue(group.getInvoices() != null ? group.getInvoices().size() : 0);
        }
        
        // Auto-size columns
        for (int i = 0; i < groupHeaders.length; i++) {
            sheet.autoSizeColumn(i);
        }
        
        // Write to byte array
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();
        
        // Set up response headers
        String filename = "payment-groups-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")) + ".xlsx";
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        responseHeaders.setContentDispositionFormData("attachment", filename);
        
        return ResponseEntity
                .ok()
                .headers(responseHeaders)
                .body(outputStream.toByteArray());
    }
    
    /**
     * Export unmatched transactions to Excel
     */
    @GetMapping("/export/unmatched-transactions")
    public ResponseEntity<byte[]> exportUnmatchedTransactions() throws IOException {
        log.info("Exporting unmatched transactions to Excel");
        
        // Create workbook and sheet
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Unmatched Transactions");
        
        // Create header row
        Row headerRow = sheet.createRow(0);
        String[] txHeaders = {"ID", "Transaction Date", "Reference Code", "Amount", 
                          "Store Location", "Type", "POS Match", "Description"};
        
        for (int i = 0; i < txHeaders.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(txHeaders[i]);
            
            // Apply header style
            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            headerStyle.setFont(font);
            cell.setCellStyle(headerStyle);
        }
        
        // Add data rows
        var transactions = matchingService.getUnmatchedTransactions();
        int rowNum = 1;
        
        for (var tx : transactions) {
            Row row = sheet.createRow(rowNum++);
            
            row.createCell(0).setCellValue(tx.getId());
            row.createCell(1).setCellValue(tx.getTransactionDate().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            row.createCell(2).setCellValue(tx.getReferenceCode() != null ? tx.getReferenceCode() : "");
            row.createCell(3).setCellValue(tx.getAmount().doubleValue());
            row.createCell(4).setCellValue(tx.getStoreLocation() != null ? tx.getStoreLocation() : "UNKNOWN");
            row.createCell(5).setCellValue(tx.getType() != null ? tx.getType() : "");
            row.createCell(6).setCellValue(tx.isPosMatch() ? "YES" : "NO");
            row.createCell(7).setCellValue(tx.getDescription() != null ? tx.getDescription() : "");
        }
        
        // Auto-size columns
        for (int i = 0; i < txHeaders.length; i++) {
            sheet.autoSizeColumn(i);
        }
        
        // Write to byte array
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();
        
        // Set up response headers
        String filename = "unmatched-transactions-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")) + ".xlsx";
        HttpHeaders txResponseHeaders = new HttpHeaders();
        txResponseHeaders.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        txResponseHeaders.setContentDispositionFormData("attachment", filename);
        
        return ResponseEntity
                .ok()
                .headers(txResponseHeaders)
                .body(outputStream.toByteArray());
    }

    @GetMapping("/download")
    public ResponseEntity<byte[]> downloadExcelReport() {
        try {
            List<PaymentGroup> paymentGroups = paymentGroupService.getAllPaymentGroups();
            Workbook workbook = createExcelReport(paymentGroups);
            
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            workbook.write(baos);
            workbook.close();
            
            byte[] excelBytes = baos.toByteArray();
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.setContentDispositionFormData("attachment", "payment_report_" + LocalDate.now() + ".xlsx");
            headers.setCacheControl("must-revalidate, post-check=0, pre-check=0");
            
            // Log report generation for audit trail
            auditService.logAction("REPORT_GENERATED", "Report", null, 
                String.format("Generated payment report with %d groups", paymentGroups.size()));
            
            return new ResponseEntity<>(excelBytes, headers, HttpStatus.OK);
        } catch (IOException e) {
            log.error("Error creating Excel report", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    private Workbook createExcelReport(List<PaymentGroup> paymentGroups) {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Payment Groups");
        
        // Create header row
        Row headerRow = sheet.createRow(0);
        headerRow.createCell(0).setCellValue("Group ID");
        headerRow.createCell(1).setCellValue("Classification");
        headerRow.createCell(2).setCellValue("Scenario Code");
        headerRow.createCell(3).setCellValue("Total Amount");
        headerRow.createCell(4).setCellValue("Transaction Count");
        headerRow.createCell(5).setCellValue("Invoice Count");
        headerRow.createCell(6).setCellValue("Client Name");
        headerRow.createCell(7).setCellValue("Store Location");
        headerRow.createCell(8).setCellValue("Created At");
        
        // Add data rows
        int rowNum = 1;
        for (PaymentGroup group : paymentGroups) {
            Row row = sheet.createRow(rowNum++);
            row.createCell(0).setCellValue(group.getId());
            row.createCell(1).setCellValue(group.getPaymentClassification() != null ? group.getPaymentClassification().toString() : "");
            row.createCell(2).setCellValue(group.getScenarioCode() != null ? group.getScenarioCode() : "");
            row.createCell(3).setCellValue(group.getTotalAmount() != null ? group.getTotalAmount().doubleValue() : 0);
            row.createCell(4).setCellValue(group.getTransactions() != null ? group.getTransactions().size() : 0);
            row.createCell(5).setCellValue(group.getInvoices() != null ? group.getInvoices().size() : 0);
            row.createCell(6).setCellValue(group.getClientName() != null ? group.getClientName() : "");
            row.createCell(7).setCellValue(group.getStoreLocation() != null ? group.getStoreLocation() : "");
            row.createCell(8).setCellValue(group.getCreatedAt() != null ? group.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : "");
        }
        
        // Auto-size columns
        for (int i = 0; i < 9; i++) {
            sheet.autoSizeColumn(i);
        }
        
        return workbook;
    }
} 