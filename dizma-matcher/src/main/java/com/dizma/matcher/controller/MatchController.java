package com.dizma.matcher.controller;

import com.dizma.matcher.dto.ComprehensiveMatchDto;
import com.dizma.matcher.model.BankTransaction;
import com.dizma.matcher.model.InvoiceRecord;
import com.dizma.matcher.model.PaymentGroup;
import com.dizma.matcher.service.BusinessMatchingService;
import com.dizma.matcher.service.ComprehensiveMatchService;
import com.dizma.matcher.service.PaymentGroupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@CrossOrigin
@Slf4j
public class MatchController {

    private final BusinessMatchingService businessMatchingService;
    private final ComprehensiveMatchService comprehensiveMatchService;
    private final PaymentGroupService paymentGroupService;
    
    /**
     * PRIMARY: Get comprehensive matches with full multi-invoice support
     * Supports both single invoice (1→1) and multi-invoice (1→many) payment scenarios
     * Includes all 4 sections: Bank, Invoice(s), Order, and Expedition Note
     * 
     * Frontend should use this endpoint for displaying matched results
     */
    @GetMapping("/matches/comprehensive")
    public ResponseEntity<List<ComprehensiveMatchDto>> getComprehensiveMatches() {
        log.info("Fetching comprehensive match data with multi-invoice support for frontend display");
        
        try {
            List<ComprehensiveMatchDto> matches = comprehensiveMatchService.getAllComprehensiveMatches();
            log.info("Successfully built {} comprehensive matches", matches.size());
            
            // If response is very large, limit it to prevent timeout/memory issues
            if (matches.size() > 500) {
                log.warn("Large response detected ({} matches), limiting to first 500 to prevent timeout", matches.size());
                matches = matches.stream().limit(500).collect(Collectors.toList());
            }
            
            // Log some details about the response structure for debugging
            if (!matches.isEmpty()) {
                ComprehensiveMatchDto first = matches.get(0);
                log.debug("Sample match structure - ID: {}, Store: {}, Confidence: {}, Invoices: {}, Orders: {}, Expeditions: {}", 
                    first.getMatchId(), first.getStoreLocation(), first.getConfidenceScore(),
                    first.getInvoiceSections() != null ? first.getInvoiceSections().size() : 0,
                    first.getOrderSections() != null ? first.getOrderSections().size() : 0,
                    first.getExpeditionSections() != null ? first.getExpeditionSections().size() : 0);
            }
            
            log.info("Returning {} comprehensive matches", matches.size());
            return ResponseEntity.ok(matches);
            
        } catch (Exception e) {
            log.error("Error building comprehensive matches: {}", e.getMessage(), e);
            
            // Instead of throwing error, return empty list to prevent frontend crashes
            // This allows the frontend to fall back gracefully
            return ResponseEntity.ok(Collections.emptyList());
        }
    }
    
    /**
     * LEGACY: Get simple matched records for backward compatibility
     * This endpoint transforms payment groups into simple MatchedRecord format
     * Used as fallback when comprehensive endpoint fails
     */
    @GetMapping("/matches")
    public ResponseEntity<List<Map<String, Object>>> getMatches() {
        log.info("Fetching legacy matched records for frontend compatibility");
        
        try {
            List<PaymentGroup> paymentGroups = paymentGroupService.getAllPaymentGroups();
            log.info("Found {} payment groups to process", paymentGroups.size());
            
            // Limit response size to prevent timeout issues
            List<PaymentGroup> limitedGroups = paymentGroups.stream()
                    .filter(group -> !group.getTransactions().isEmpty() && !group.getInvoices().isEmpty())
                    .limit(1000) // Limit to first 1000 matches to prevent timeout
                    .collect(Collectors.toList());
            
            List<Map<String, Object>> matchedRecords = limitedGroups.stream()
                    .map(this::convertToLegacyMatchedRecord)
                    .collect(Collectors.toList());
            
            log.info("Returning {} legacy matched records (limited from {} total)", 
                    matchedRecords.size(), paymentGroups.size());
            return ResponseEntity.ok(matchedRecords);
            
        } catch (Exception e) {
            log.error("Error processing legacy matched records: {}", e.getMessage(), e);
            
            // Return empty list instead of error to prevent frontend crashes
            return ResponseEntity.ok(Collections.emptyList());
        }
    }
    
    /**
     * DEBUG: Simple comprehensive endpoint for testing
     */
    @GetMapping("/matches/comprehensive/debug")
    public ResponseEntity<Map<String, Object>> getComprehensiveMatchesDebug() {
        log.info("Debug: Fetching comprehensive match data");
        
        try {
            List<PaymentGroup> paymentGroups = paymentGroupService.getAllPaymentGroups();
            log.info("Debug: Found {} payment groups", paymentGroups.size());
            
            Map<String, Object> response = new HashMap<>();
            response.put("totalGroups", paymentGroups.size());
            response.put("message", "Debug endpoint working");
            
            // Try to build just one comprehensive match to test
            if (!paymentGroups.isEmpty()) {
                try {
                    PaymentGroup firstGroup = paymentGroups.get(0);
                    ComprehensiveMatchDto firstMatch = comprehensiveMatchService.buildComprehensiveMatch(firstGroup);
                    response.put("sampleMatchBuilt", firstMatch != null);
                    if (firstMatch != null) {
                        response.put("sampleMatchId", firstMatch.getMatchId());
                        response.put("sampleStoreLocation", firstMatch.getStoreLocation());
                    }
                } catch (Exception e) {
                    log.error("Debug: Error building sample match: {}", e.getMessage(), e);
                    response.put("sampleMatchError", e.getMessage());
                }
            }
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Debug: Error in comprehensive debug: {}", e.getMessage(), e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", e.getMessage());
            errorResponse.put("type", e.getClass().getSimpleName());
            return ResponseEntity.ok(errorResponse);
        }
    }
    
    /**
     * Convert PaymentGroup to legacy MatchedRecord format for frontend compatibility
     */
    private Map<String, Object> convertToLegacyMatchedRecord(PaymentGroup group) {
        Map<String, Object> record = new HashMap<>();
        
        // Get primary transaction and invoice
        BankTransaction transaction = group.getTransactions().get(0);
        InvoiceRecord invoice = group.getInvoices().get(0);
        
        // Basic match info
        record.put("id", group.getId());
        record.put("matchScore", group.getConfidenceScore() != null ? group.getConfidenceScore().intValue() : 85);
        record.put("matchType", group.getScenarioCode() != null ? group.getScenarioCode() : "LEGACY");
        record.put("storeLocation", invoice.getStoreLocation());
        
        // Bank transaction data
        Map<String, Object> bankTransaction = new HashMap<>();
        bankTransaction.put("id", transaction.getId());
        bankTransaction.put("amount", transaction.getAmount());
        bankTransaction.put("transactionDate", transaction.getTransactionDate().toString());
        bankTransaction.put("date", transaction.getTransactionDate().toString());
        bankTransaction.put("description", transaction.getDescription());
        bankTransaction.put("referenceCode", transaction.getReferenceCode());
//        bankTransaction.put("beneficiary", transaction.getBeneficiary());
        bankTransaction.put("matched", transaction.isMatched());
        record.put("bankTransaction", bankTransaction);
        
        // Invoice record data
        Map<String, Object> invoiceRecord = new HashMap<>();
        invoiceRecord.put("id", invoice.getId());
        invoiceRecord.put("invoiceNumber", invoice.getInvoiceNumber());
        invoiceRecord.put("storeLocation", invoice.getStoreLocation());
        invoiceRecord.put("amount", invoice.getAmount());
        invoiceRecord.put("invoiceDate", invoice.getInvoiceDate().toString());
        invoiceRecord.put("date", invoice.getInvoiceDate().toString());
        invoiceRecord.put("orderNumber", invoice.getOrderNumber());
        invoiceRecord.put("clientName", invoice.getClientName());
        invoiceRecord.put("matched", invoice.isMatched());
        record.put("invoiceRecord", invoiceRecord);
        
        // Also add as "invoice" for backward compatibility
        record.put("invoice", invoiceRecord);
        
        return record;
    }
    
    /**
     * Get unmatched bank transactions for frontend display
     */
    @GetMapping("/unmatched/bank")
    public ResponseEntity<List<BankTransaction>> getUnmatchedBankTransactions() {
        log.info("Fetching unmatched bank transactions");
        return ResponseEntity.ok(businessMatchingService.getUnmatchedTransactions());
    }
    
    /**
     * Get unmatched invoices for frontend display
     */
    @GetMapping("/unmatched/invoice")
    public ResponseEntity<List<InvoiceRecord>> getUnmatchedInvoices() {
        log.info("Fetching unmatched invoices");
        return ResponseEntity.ok(businessMatchingService.getUnmatchedInvoiceRecords());
    }
} 