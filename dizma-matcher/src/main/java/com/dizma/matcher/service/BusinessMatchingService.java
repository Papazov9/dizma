package com.dizma.matcher.service;

import com.dizma.matcher.model.BankTransaction;
import com.dizma.matcher.model.InvoiceRecord;
import com.dizma.matcher.model.PaymentClassification;
import com.dizma.matcher.model.PaymentGroup;
import com.dizma.matcher.repository.BankTransactionRepository;
import com.dizma.matcher.repository.InvoiceRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Enhanced business matching service that supports both single and multi-invoice matching.
 * Handles transaction-invoice matching with business rules and creates payment groups.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class BusinessMatchingService {

    private final BankTransactionRepository transactionRepository;
    private final InvoiceRecordRepository invoiceRepository;
    private final PaymentGroupService paymentGroupService;

    private static final BigDecimal AMOUNT_TOLERANCE = new BigDecimal("1.00");
    private static final long MAX_DAYS_BEFORE = 35; // Extended for month-end scenarios

    /**
     * Main matching process - supports both single and multi-invoice matching.
     * Strategy: First find all high-confidence 1-to-1 matches, then handle complex scenarios.
     */
    @Transactional
    public void performEnhancedMatching() {
        log.info("Starting enhanced business matching process");
        
        List<BankTransaction> unmatchedTransactions = new ArrayList<>(getUnmatchedTransactions());
        List<InvoiceRecord> unmatchedInvoices = new ArrayList<>(getUnmatchedInvoiceRecords());
        
        log.info("Found {} unmatched transactions and {} unmatched invoices", 
                unmatchedTransactions.size(), unmatchedInvoices.size());

        int singleMatchCount = 0;
        int multiMatchCount = 0;
        
        // Phase 1: Find all high-confidence 1-to-1 matches
        List<SingleMatchCandidate> singleMatches = findAllSingleMatches(unmatchedTransactions, unmatchedInvoices);
        
        // Sort by confidence score (highest first)
        singleMatches.sort((a, b) -> Double.compare(b.confidenceScore, a.confidenceScore));
        
        // Process high-confidence single matches (>= 80%)
        for (SingleMatchCandidate match : singleMatches) {
            if (match.confidenceScore >= 80.0) {
                // Create payment group
                createSingleInvoicePaymentGroup(match.transaction, match.invoice);
                
                // Remove from unmatched pools
                unmatchedTransactions.remove(match.transaction);
                unmatchedInvoices.remove(match.invoice);
                
                singleMatchCount++;
                log.info("Created 1-to-1 match with {}% confidence: Transaction {} -> Invoice {}", 
                        match.confidenceScore, match.transaction.getId(), match.invoice.getInvoiceNumber());
            }
        }
        
        // Phase 2: Process remaining unmatched transactions for multi-invoice scenarios
        for (BankTransaction transaction : unmatchedTransactions) {
            List<InvoiceRecord> multiMatches = findMultiInvoiceMatch(transaction, unmatchedInvoices);
            
            if (!multiMatches.isEmpty()) {
                // Create payment group for multi-invoice match
                createMultiInvoicePaymentGroup(transaction, multiMatches);
                
                // Remove matched invoices from pool
                unmatchedInvoices.removeAll(multiMatches);
                
                multiMatchCount++;
            }
        }
        
        log.info("Business matching completed. Created {} single matches and {} multi-invoice matches", 
                singleMatchCount, multiMatchCount);
        log.info("Remaining unmatched: {} transactions, {} invoices", 
                unmatchedTransactions.size() - singleMatchCount - multiMatchCount, 
                unmatchedInvoices.size());
    }

    /**
     * Inner class to hold match candidates with confidence scores
     */
    private static class SingleMatchCandidate {
        final BankTransaction transaction;
        final InvoiceRecord invoice;
        final double confidenceScore;
        
        SingleMatchCandidate(BankTransaction transaction, InvoiceRecord invoice, double confidenceScore) {
            this.transaction = transaction;
            this.invoice = invoice;
            this.confidenceScore = confidenceScore;
        }
    }
    
    /**
     * Find all possible 1-to-1 matches with confidence scores.
     */
    private List<SingleMatchCandidate> findAllSingleMatches(List<BankTransaction> transactions, List<InvoiceRecord> invoices) {
        List<SingleMatchCandidate> candidates = new ArrayList<>();
        
        for (BankTransaction transaction : transactions) {
            for (InvoiceRecord invoice : invoices) {
                if (isValidMatch(transaction, invoice)) {
                    double score = calculateMatchScore(transaction, invoice) * 100; // Convert to percentage
                    
                    if (score >= 60.0) { // Only consider matches with at least 60% confidence
                        candidates.add(new SingleMatchCandidate(transaction, invoice, score));
                    }
                }
            }
        }
        
        return candidates;
    }
    
    /**
     * Find the best single invoice match for a transaction.
     */
    private InvoiceRecord findBestSingleMatch(BankTransaction transaction, List<InvoiceRecord> invoices) {
        InvoiceRecord bestMatch = null;
        double bestScore = 0.0;

        for (InvoiceRecord invoice : invoices) {
            if (invoice.isMatched()) continue;

            if (isValidMatch(transaction, invoice)) {
                double score = calculateMatchScore(transaction, invoice);
                if (score > bestScore) {
                    bestScore = score;
                    bestMatch = invoice;
                }
            }
        }

        return bestScore > 0.6 ? bestMatch : null; // Only return if confidence > 60%
    }

    /**
     * Check if transaction and invoice can be matched.
     */
    private boolean isValidMatch(BankTransaction transaction, InvoiceRecord invoice) {
        // Date validation: invoice date must be on or before transaction date
        if (invoice.getInvoiceDate() != null && transaction.getTransactionDate() != null) {
            LocalDateTime txDateTime = transaction.getTransactionDate();
            LocalDateTime invDateTime = invoice.getInvoiceDate().atStartOfDay();
            
            if (invDateTime.isAfter(txDateTime)) {
                return false; // Invoice after transaction = invalid
            }
            
            long daysBetween = ChronoUnit.DAYS.between(invDateTime.toLocalDate(), txDateTime.toLocalDate());
            if (daysBetween > MAX_DAYS_BEFORE) {
                return false; // Too old
            }
        }

        // Amount validation: must be within tolerance
        if (transaction.getAmount() != null && invoice.getAmount() != null) {
            BigDecimal difference = transaction.getAmount().subtract(invoice.getAmount()).abs();
            if (difference.compareTo(AMOUNT_TOLERANCE) > 0) {
                return false; // Amount difference too large
            }
        }

        return true;
    }

    /**
     * Calculate match confidence score with detailed breakdown.
     * Returns a score between 0.0 and 1.0 (multiply by 100 for percentage).
     */
    private double calculateMatchScore(BankTransaction transaction, InvoiceRecord invoice) {
        double score = 0.0;
        
        // Component weights
        final double AMOUNT_WEIGHT = 0.35;    // 35%
        final double DATE_WEIGHT = 0.25;      // 25%
        final double STORE_WEIGHT = 0.20;     // 20%
        final double INVOICE_NUM_WEIGHT = 0.10; // 10%
        final double CLIENT_NAME_WEIGHT = 0.10; // 10%

        // 1. Amount match (35%)
        if (transaction.getAmount() != null && invoice.getAmount() != null) {
            BigDecimal difference = transaction.getAmount().subtract(invoice.getAmount()).abs();
            
            if (difference.compareTo(BigDecimal.ZERO) == 0) {
                score += AMOUNT_WEIGHT; // Exact match = 35%
            } else if (difference.compareTo(AMOUNT_TOLERANCE) <= 0) {
                // Within tolerance: scale linearly (1 BGN difference = 30%, 0.5 BGN = 32.5%)
                double tolerance_ratio = 1.0 - (difference.doubleValue() / AMOUNT_TOLERANCE.doubleValue());
                score += AMOUNT_WEIGHT * (0.85 + 0.15 * tolerance_ratio); // 30-35%
            }
        }

        // 2. Date proximity (25%)
        if (invoice.getInvoiceDate() != null && transaction.getTransactionDate() != null) {
            long daysBetween = ChronoUnit.DAYS.between(
                invoice.getInvoiceDate(), 
                transaction.getTransactionDate().toLocalDate()
            );
            
            if (daysBetween == 0) {
                score += DATE_WEIGHT; // Same day = 25%
            } else if (daysBetween <= 3) {
                score += DATE_WEIGHT * 0.9; // 1-3 days = 22.5%
            } else if (daysBetween <= 7) {
                score += DATE_WEIGHT * 0.7; // 4-7 days = 17.5%
            } else if (daysBetween <= 14) {
                score += DATE_WEIGHT * 0.5; // 8-14 days = 12.5%
            } else if (daysBetween <= MAX_DAYS_BEFORE) {
                score += DATE_WEIGHT * 0.3; // 15-35 days = 7.5%
            }
        }

        // 3. Store location match (20%)
        boolean storeMatches = false;
        if (transaction.getStoreLocation() != null && invoice.getStoreLocation() != null) {
            if (!transaction.getStoreLocation().equals("UNKNOWN") && !invoice.getStoreLocation().equals("UNKNOWN")) {
                if (transaction.getStoreLocation().equals(invoice.getStoreLocation())) {
                    score += STORE_WEIGHT; // Exact store match = 20%
                    storeMatches = true;
                } else {
                    // Different stores = 0% (strong negative signal)
                }
            } else {
                // One or both unknown = neutral 10%
                score += STORE_WEIGHT * 0.5;
            }
        } else {
            // No store info = neutral 10%
            score += STORE_WEIGHT * 0.5;
        }

        // 4. Invoice number match in transaction description (10%)
        if (invoice.getInvoiceNumber() != null && transaction.getDescription() != null) {
            if (transaction.getDescription().contains(invoice.getInvoiceNumber())) {
                score += INVOICE_NUM_WEIGHT; // Found in description = 10%
            }
        }
        // Also check if extracted invoice number matches
        if (transaction.getInvoiceNumber() != null && invoice.getInvoiceNumber() != null) {
            if (transaction.getInvoiceNumber().equals(invoice.getInvoiceNumber())) {
                score += INVOICE_NUM_WEIGHT; // Direct match = 10% (can stack for 20% total)
            }
        }

        // 5. Client name similarity (10%)
        if (invoice.getClientName() != null && transaction.getDescription() != null) {
            String clientNameNormalized = invoice.getClientName().toUpperCase().trim();
            String descriptionNormalized = transaction.getDescription().toUpperCase();
            
            // Simple check for client name in transaction description
            if (descriptionNormalized.contains(clientNameNormalized) || 
                (clientNameNormalized.length() > 5 && descriptionNormalized.contains(clientNameNormalized.substring(0, 5)))) {
                score += CLIENT_NAME_WEIGHT; // Client name found = 10%
            }
        }

        return score;
    }

    /**
     * Gets all unmatched transactions - compatible with UnifiedUploadController.
     */
    public List<BankTransaction> getUnmatchedTransactions() {
        return transactionRepository.findUnmatchedTransactions();
    }

    /**
     * Gets all unmatched invoice records - compatible with UnifiedUploadController.
     */
    public List<InvoiceRecord> getUnmatchedInvoiceRecords() {
        return invoiceRepository.findUnmatchedInvoiceRecords();
    }
    
    /**
     * Find multiple invoices that together match a transaction amount.
     * This handles cases where one payment covers multiple invoices.
     */
    private List<InvoiceRecord> findMultiInvoiceMatch(BankTransaction transaction, List<InvoiceRecord> invoices) {
        List<InvoiceRecord> multiMatches = new ArrayList<>();
        BigDecimal targetAmount = transaction.getAmount();
        
        // Filter invoices that could be part of this payment (date and store constraints)
        List<InvoiceRecord> candidateInvoices = invoices.stream()
                .filter(inv -> !inv.isMatched())
                .filter(inv -> isValidDateForMatch(transaction, inv))
                .filter(inv -> isValidStoreForMatch(transaction, inv))
                .collect(Collectors.toList());
        
        // Try to find a combination of invoices that sum to the transaction amount
        BigDecimal currentSum = BigDecimal.ZERO;
        for (InvoiceRecord invoice : candidateInvoices) {
            BigDecimal newSum = currentSum.add(invoice.getAmount());
            
            // Check if adding this invoice would exceed the target (with tolerance)
            if (newSum.subtract(targetAmount).abs().compareTo(AMOUNT_TOLERANCE) <= 0) {
                // Perfect match found
                multiMatches.add(invoice);
                return multiMatches;
            } else if (newSum.compareTo(targetAmount) < 0) {
                // Still under target, add this invoice
                multiMatches.add(invoice);
                currentSum = newSum;
            }
        }
        
        // Check if we found a valid multi-invoice match
        BigDecimal totalAmount = multiMatches.stream()
                .map(InvoiceRecord::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        if (totalAmount.subtract(targetAmount).abs().compareTo(AMOUNT_TOLERANCE) <= 0) {
            return multiMatches;
        }
        
        // No valid combination found
        return new ArrayList<>();
    }
    
    /**
     * Create a payment group for a single invoice match with confidence score.
     */
    private void createSingleInvoicePaymentGroup(BankTransaction transaction, InvoiceRecord invoice) {
        // Calculate confidence score for this match
        double confidenceScore = calculateMatchScore(transaction, invoice) * 100;
        
        // Determine classification
        boolean hasExpeditionNote = invoice.getExpeditionNote() != null && !invoice.getExpeditionNote().isEmpty();
        boolean hasOrderNumber = invoice.getOrderNumber() != null && !invoice.getOrderNumber().isEmpty();
        String scenarioCode = invoice.getScenarioCode();
        
        PaymentClassification classification = paymentGroupService.classifyPayment(
                scenarioCode, hasExpeditionNote, hasOrderNumber, true);
        
        // Create payment group with confidence score
        PaymentGroup group = paymentGroupService.createPaymentGroup(
                List.of(transaction),
                List.of(invoice),
                classification,
                scenarioCode
        );
        
        // Update confidence score
        group.setConfidenceScore(confidenceScore);
        
        log.debug("Created single-invoice payment group with {}% confidence: transaction {} -> invoice {}", 
                confidenceScore, transaction.getId(), invoice.getInvoiceNumber());
    }
    
    /**
     * Create a payment group for a multi-invoice match.
     */
    private void createMultiInvoicePaymentGroup(BankTransaction transaction, List<InvoiceRecord> invoices) {
        // For multi-invoice, use the first invoice's scenario code
        String scenarioCode = invoices.stream()
                .map(InvoiceRecord::getScenarioCode)
                .filter(code -> code != null && !code.isEmpty())
                .findFirst()
                .orElse(null);
        
        // Multi-invoice payments are typically direct sales
        PaymentClassification classification = PaymentClassification.DIRECT_SALE;
        
        // Create payment group
        paymentGroupService.createPaymentGroup(
                List.of(transaction),
                invoices,
                classification,
                scenarioCode
        );
        
        String invoiceNumbers = invoices.stream()
                .map(InvoiceRecord::getInvoiceNumber)
                .collect(Collectors.joining(", "));
        
        log.debug("Created multi-invoice payment group: transaction {} -> invoices [{}]", 
                transaction.getId(), invoiceNumbers);
    }
    
    /**
     * Check if the invoice date is valid for matching with the transaction.
     */
    private boolean isValidDateForMatch(BankTransaction transaction, InvoiceRecord invoice) {
        if (invoice.getInvoiceDate() == null || transaction.getTransactionDate() == null) {
            return false;
        }
        
        LocalDateTime txDateTime = transaction.getTransactionDate();
        LocalDateTime invDateTime = invoice.getInvoiceDate().atStartOfDay();
        
        // Invoice date must not be after transaction date
        if (invDateTime.isAfter(txDateTime)) {
            return false;
        }
        
        // Check if within tolerance
        long daysBetween = ChronoUnit.DAYS.between(invDateTime.toLocalDate(), txDateTime.toLocalDate());
        return daysBetween <= MAX_DAYS_BEFORE;
    }
    
    /**
     * Check if the store locations are compatible for matching.
     */
    private boolean isValidStoreForMatch(BankTransaction transaction, InvoiceRecord invoice) {
        // If either doesn't have store info, consider it valid
        if (transaction.getStoreLocation() == null || invoice.getStoreLocation() == null ||
            "UNKNOWN".equals(transaction.getStoreLocation()) || "UNKNOWN".equals(invoice.getStoreLocation())) {
            return true;
        }
        
        // Otherwise, stores must match
        return transaction.getStoreLocation().equals(invoice.getStoreLocation());
    }
} 