package com.dizma.matcher.service;

import com.dizma.matcher.model.*;
import com.dizma.matcher.repository.BankTransactionRepository;
import com.dizma.matcher.repository.InvoiceRecordRepository;
import com.dizma.matcher.repository.PaymentGroupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentGroupService {

    private final PaymentGroupRepository paymentGroupRepository;
    private final BankTransactionRepository bankTransactionRepository;
    private final InvoiceRecordRepository invoiceRecordRepository;
    private final AuditService auditService;
    
    /**
     * Creates a new payment group with the given transactions and invoices
     */
    @Transactional
    public PaymentGroup createPaymentGroup(List<BankTransaction> transactions, List<InvoiceRecord> invoices, 
                                           PaymentClassification classification, String scenarioCode) {
        if (transactions.isEmpty() && invoices.isEmpty()) {
            throw new IllegalArgumentException("Cannot create a payment group with no transactions or invoices");
        }
        
        // Calculate total amount from transactions
        BigDecimal totalAmount = transactions.stream()
                .map(BankTransaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        // Get client name from invoices if available
        String clientName = "";
        if (!invoices.isEmpty() && invoices.get(0).getPaymentGroup() != null) {
            clientName = invoices.get(0).getPaymentGroup().getClientName();
        }
        
        // Create new payment group
        PaymentGroup group = PaymentGroup.builder()
                .scenarioCode(scenarioCode)
                .clientName(clientName)
                .totalAmount(totalAmount)
                .createdAt(LocalDateTime.now())
                .classification(classification)
                .confidenceScore(calculateGroupConfidenceScore(transactions, invoices))
                .build();
        
        // Save payment group
        PaymentGroup savedGroup = paymentGroupRepository.save(group);
        
        // Associate transactions with the payment group and set classification
        for (BankTransaction transaction : transactions) {
            transaction.setPaymentGroup(savedGroup);
            transaction.setClassification(classification);
            transaction.setMatched(true);
            bankTransactionRepository.save(transaction);
        }
        
        // Associate invoices with the payment group and set classification
        for (InvoiceRecord invoice : invoices) {
            invoice.setPaymentGroup(savedGroup);
            invoice.setClassification(classification);
            invoice.setMatched(true);
            invoiceRecordRepository.save(invoice);
        }
        
        // Log the match creation
        String matchType = classification.toString();
        if (transactions.size() == 1 && invoices.size() == 1) {
            auditService.logMatch(transactions.get(0).getId(), invoices.get(0).getId(), 
                                matchType, 0.95); // High confidence for automatic matches
        } else {
            String description = String.format("Created %s match with %d transactions and %d invoices", 
                                             matchType, transactions.size(), invoices.size());
            auditService.logAction("MATCH", "PaymentGroup", savedGroup.getId(), description);
        }
        
        return savedGroup;
    }
    
    /**
     * Links a new transaction to an existing payment group
     */
    @Transactional
    public PaymentGroup linkTransactionToGroup(Long transactionId, Long groupId) {
        BankTransaction transaction = bankTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new RuntimeException("Transaction not found"));
        PaymentGroup group = paymentGroupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Payment group not found"));
        
        transaction.setPaymentGroup(group);
        transaction.setMatched(true);
        transaction.setClassification(group.getClassification());
        bankTransactionRepository.save(transaction);
        
        // Log the manual link
        auditService.logManualLink("BankTransaction", transactionId, groupId);
        
        // Update total amount
        group.setTotalAmount(group.getTotalAmount().add(transaction.getAmount()));
        return paymentGroupRepository.save(group);
    }
    
    /**
     * Links a new invoice to an existing payment group
     */
    @Transactional
    public PaymentGroup linkInvoiceToGroup(Long invoiceId, Long groupId) {
        InvoiceRecord invoice = invoiceRecordRepository.findById(invoiceId)
                .orElseThrow(() -> new RuntimeException("Invoice not found"));
        PaymentGroup group = paymentGroupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Payment group not found"));
        
        invoice.setPaymentGroup(group);
        invoice.setMatched(true);
        invoice.setClassification(group.getClassification());
        invoiceRecordRepository.save(invoice);
        
        // Log the manual link
        auditService.logManualLink("InvoiceRecord", invoiceId, groupId);
        
        return group;
    }
    
    /**
     * Determines the appropriate payment classification based on scenario code and data
     */
    public PaymentClassification classifyPayment(String scenarioCode, boolean hasExpeditionNote, 
                                                boolean hasOrderNumber, boolean isFirstPayment) {
        // If scenario code is provided, use ScenarioCodeMapper
        if (scenarioCode != null && !scenarioCode.isEmpty()) {
            PaymentClassification classification = com.dizma.matcher.util.ScenarioCodeMapper.getClassificationForScenario(scenarioCode);
            
            // For C codes (complex scenarios), we need additional context
            if (com.dizma.matcher.util.ScenarioCodeMapper.isComplexScenario(scenarioCode)) {
                // If this is the first payment in a complex scenario, it's a prepayment
                // If it's the second payment, it's a final payment
                if (isFirstPayment) {
                    return PaymentClassification.PREPAYMENT;
                } else {
                    return PaymentClassification.FINAL_PAYMENT;
                }
            }
            
            return classification;
        }
        
        // Fall back to rule-based classification if no scenario code
        if (hasExpeditionNote && !hasOrderNumber) {
            // Has expedition note but no order = Direct sale
            return PaymentClassification.DIRECT_SALE;
        } else if (!hasExpeditionNote && hasOrderNumber) {
            // Has order but no expedition note = Prepayment
            return PaymentClassification.PREPAYMENT;
        } else if (hasExpeditionNote && hasOrderNumber) {
            // Has both = Final payment (completing a prepaid order)
            return PaymentClassification.FINAL_PAYMENT;
        }
        
        // Default to UNMATCHED instead of DIRECT_SALE
        return PaymentClassification.UNMATCHED;
    }
    
    /**
     * Calculates the confidence score for a payment group based on its transactions and invoices
     * Enhanced for multi-invoice scenarios with contractor similarity and contract/order correlations
     */
    private Double calculateGroupConfidenceScore(List<BankTransaction> transactions, List<InvoiceRecord> invoices) {
        if (transactions.isEmpty() || invoices.isEmpty()) {
            return 0.5; // Medium confidence for partial matches
        }
        
        // Base confidence calculation
        double baseConfidence = 60.0; // Start with reasonable base
        
        // 1. Exact amount match provides highest confidence (30 points)
        BigDecimal txTotal = transactions.stream()
                .map(BankTransaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        BigDecimal invTotal = invoices.stream()
                .map(InvoiceRecord::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        boolean exactAmountMatch = txTotal.equals(invTotal);
        double amountDifference = txTotal.subtract(invTotal).abs().doubleValue();
        
        if (exactAmountMatch) {
            baseConfidence += 30.0;
        } else if (amountDifference <= 1.0) {
            baseConfidence += 25.0; // Close amount match within ±1.00 tolerance
        } else if (amountDifference <= 5.0) {
            baseConfidence += 15.0; // Reasonable amount match within ±5.00
        }
        
        // 2. Contractor name similarity for multi-invoice scenarios (25 points)
        if (invoices.size() > 1) {
            double contractorConfidence = calculateContractorSimilarityConfidence(transactions, invoices);
            baseConfidence += contractorConfidence * 25.0;
        } else {
            // Single invoice - use simpler contractor matching
            double contractorConfidence = calculateSingleInvoiceContractorConfidence(transactions.get(0), invoices.get(0));
            baseConfidence += contractorConfidence * 20.0;
        }
        
        // 3. Date proximity confidence (15 points)
        double dateConfidence = calculateDateProximityConfidence(transactions, invoices);
        baseConfidence += dateConfidence * 15.0;
        
        // 4. Metadata presence bonus (5 points)
        double metadataConfidence = invoices.stream()
                .map(InvoiceRecord::isHasMetadata)
                .filter(Boolean::booleanValue)
                .count() / (double) invoices.size();
        baseConfidence += metadataConfidence * 5.0;
        
        // 5. ENHANCED: Contract/Order number correlation bonus (10 points)
        double contractCorrelationBonus = calculateContractOrderCorrelationBonus(transactions, invoices);
        baseConfidence += contractCorrelationBonus;
        
        // 6. Multi-invoice consistency bonus (5 points)
        if (invoices.size() > 1) {
            double consistencyBonus = calculateMultiInvoiceConsistencyBonus(invoices);
            baseConfidence += consistencyBonus * 5.0;
        }
        
        // 7. Store location consistency (5 points)
        double storeConsistency = calculateStoreLocationConsistency(transactions, invoices);
        baseConfidence += storeConsistency * 5.0;
        
        return Math.min(100.0, Math.max(0.0, baseConfidence));
    }
    
    /**
     * Calculate contractor similarity confidence for multi-invoice scenarios
     */
    private double calculateContractorSimilarityConfidence(List<BankTransaction> transactions, List<InvoiceRecord> invoices) {
        if (transactions.isEmpty() || invoices.isEmpty()) return 0.0;
        
        BankTransaction transaction = transactions.get(0);
        String transactionContractor = extractContractorFromTransaction(transaction);
        
        if (transactionContractor == null) return 0.5; // Default confidence if no contractor info
        
        // Calculate average similarity across all invoices
        double totalSimilarity = 0.0;
        int validComparisons = 0;
        
        for (InvoiceRecord invoice : invoices) {
            if (invoice.getClientName() != null) {
                double similarity = calculateNameSimilarity(transactionContractor, invoice.getClientName());
                totalSimilarity += similarity;
                validComparisons++;
            }
        }
        
        if (validComparisons == 0) return 0.5;
        
        double averageSimilarity = totalSimilarity / validComparisons;
        
        // High bonus for average similarity above 90%
        if (averageSimilarity >= 0.90) return 1.0;
        if (averageSimilarity >= 0.80) return 0.8;
        if (averageSimilarity >= 0.70) return 0.6;
        if (averageSimilarity >= 0.60) return 0.4;
        
        return 0.2; // Low confidence for poor contractor matching
    }
    
    /**
     * Calculate contractor confidence for single invoice scenario
     */
    private double calculateSingleInvoiceContractorConfidence(BankTransaction transaction, InvoiceRecord invoice) {
        String transactionContractor = extractContractorFromTransaction(transaction);
        
        if (transactionContractor == null || invoice.getClientName() == null) {
            return 0.5; // Default confidence if no contractor info
        }
        
        return calculateNameSimilarity(transactionContractor, invoice.getClientName());
    }
    
    /**
     * Calculate date proximity confidence
     */
    private double calculateDateProximityConfidence(List<BankTransaction> transactions, List<InvoiceRecord> invoices) {
        if (transactions.isEmpty() || invoices.isEmpty()) return 0.0;
        
        LocalDate transactionDate = transactions.get(0).getTransactionDate().toLocalDate();
        
        double totalProximity = 0.0;
        int validDates = 0;
        
        for (InvoiceRecord invoice : invoices) {
            if (invoice.getInvoiceDate() != null) {
                long daysDifference = Math.abs(transactionDate.toEpochDay() - invoice.getInvoiceDate().toEpochDay());
                
                // Perfect score for same day, declining score for older invoices
                if (daysDifference == 0) {
                    totalProximity += 1.0;
                } else if (daysDifference <= 3) {
                    totalProximity += 0.9;
                } else if (daysDifference <= 7) {
                    totalProximity += 0.7;
                } else if (daysDifference <= 10) {
                    totalProximity += 0.5;
                } else {
                    totalProximity += 0.2;
                }
                validDates++;
            }
        }
        
        return validDates > 0 ? totalProximity / validDates : 0.5;
    }
    
    /**
     * ENHANCED: Calculate bonus for contract/order number correlations
     */
    private double calculateContractOrderCorrelationBonus(List<BankTransaction> transactions, List<InvoiceRecord> invoices) {
        if (transactions.isEmpty()) return 0.0;
        
        String transactionDescription = transactions.get(0).getDescription();
        if (transactionDescription == null) return 0.0;
        
        double bonus = 0.0;
        
        // Look for contract numbers in transaction description
        List<String> contractNumbers = extractContractNumbers(transactionDescription);
        
        // Look for order numbers in transaction description
        List<String> orderNumbers = extractOrderNumbers(transactionDescription);
        
        // Check if any invoice order numbers match extracted contract/order numbers
        for (InvoiceRecord invoice : invoices) {
            if (invoice.getOrderNumber() != null) {
                // Check against extracted contract numbers
                for (String contractNumber : contractNumbers) {
                    if (invoice.getOrderNumber().contains(contractNumber) || 
                        contractNumber.contains(invoice.getOrderNumber())) {
                        bonus += 5.0; // 5 point bonus per correlation
                        break;
                    }
                }
                
                // Check against extracted order numbers
                for (String orderNumber : orderNumbers) {
                    if (invoice.getOrderNumber().equals(orderNumber)) {
                        bonus += 8.0; // 8 point bonus for exact order match
                        break;
                    }
                }
            }
        }
        
        return Math.min(10.0, bonus); // Cap at 10 points total
    }
    
    /**
     * Extract contract numbers from transaction description
     */
    private List<String> extractContractNumbers(String description) {
        List<String> contractNumbers = new ArrayList<>();
        
        // Look for patterns like "contract .NTYPE.000000000000.OPNAT.J"
        java.util.regex.Pattern contractPattern = java.util.regex.Pattern.compile(
            "(?i)contract\\s*[\\.]?([A-Z0-9\\.]+)", 
            java.util.regex.Pattern.CASE_INSENSITIVE
        );
        
        java.util.regex.Matcher matcher = contractPattern.matcher(description);
        while (matcher.find()) {
            contractNumbers.add(matcher.group(1));
        }
        
        // Look for other contract-like patterns
        java.util.regex.Pattern contractPattern2 = java.util.regex.Pattern.compile(
            "\\b(\\d{8,})\\b" // Long numeric sequences that might be contract IDs
        );
        
        matcher = contractPattern2.matcher(description);
        while (matcher.find()) {
            contractNumbers.add(matcher.group(1));
        }
        
        return contractNumbers;
    }
    
    /**
     * Extract order numbers from transaction description
     */
    private List<String> extractOrderNumbers(String description) {
        List<String> orderNumbers = new ArrayList<>();
        
        // Look for patterns like "Order 12345" or "ORDER: 67890"
        java.util.regex.Pattern orderPattern = java.util.regex.Pattern.compile(
            "(?i)order\\s*[:\\.\\s]*(\\d+)", 
            java.util.regex.Pattern.CASE_INSENSITIVE
        );
        
        java.util.regex.Matcher matcher = orderPattern.matcher(description);
        while (matcher.find()) {
            orderNumbers.add(matcher.group(1));
        }
        
        return orderNumbers;
    }
    
    /**
     * Calculate multi-invoice consistency bonus
     */
    private double calculateMultiInvoiceConsistencyBonus(List<InvoiceRecord> invoices) {
        if (invoices.size() <= 1) return 1.0;
        
        // Check contractor name consistency
        String firstContractor = invoices.get(0).getClientName();
        if (firstContractor == null) return 0.5;
        
        double consistency = 1.0;
        
        for (int i = 1; i < invoices.size(); i++) {
            InvoiceRecord invoice = invoices.get(i);
            if (invoice.getClientName() == null) {
                consistency -= 0.2;
            } else {
                double similarity = calculateNameSimilarity(firstContractor, invoice.getClientName());
                if (similarity < 0.90) {
                    consistency -= (1.0 - similarity) * 0.5; // Penalty for inconsistent names
                }
            }
        }
        
        return Math.max(0.0, consistency);
    }
    
    /**
     * Calculate store location consistency
     */
    private double calculateStoreLocationConsistency(List<BankTransaction> transactions, List<InvoiceRecord> invoices) {
        // Simple check - if we have store info and it matches, give bonus
        if (transactions.isEmpty() || invoices.isEmpty()) return 0.5;
        
        String txStore = transactions.get(0).getStoreLocation();
        if (txStore == null || "UNKNOWN".equals(txStore)) return 0.5;
        
        long matchingStores = invoices.stream()
                .filter(inv -> txStore.equals(inv.getStoreLocation()))
                .count();
        
        return (double) matchingStores / invoices.size();
    }
    
    // Helper methods from EnhancedMatchingService - simplified versions
    private String extractContractorFromTransaction(BankTransaction transaction) {
        if (transaction.getDescription() == null) return null;
        
        String description = transaction.getDescription();
        String[] parts = description.split("\\s+");
        
        StringBuilder contractor = new StringBuilder();
        boolean foundContractor = false;
        
        for (String part : parts) {
            if (part.matches("(?i)(получен|кредитен|превод|плащане|от|на|към|за|по|под|договор|contract|utilization|consumer|credit|financing)")) {
                continue;
            }
            
            if (part.matches("[A-ZА-Я][A-ZА-Я0-9]*") && part.length() > 2) {
                if (contractor.length() > 0) contractor.append(" ");
                contractor.append(part);
                foundContractor = true;
            } else if (foundContractor && contractor.length() > 0) {
                break;
            }
        }
        
        return contractor.toString().trim().isEmpty() ? null : contractor.toString().trim();
    }
    
    private double calculateNameSimilarity(String name1, String name2) {
        if (name1 == null || name2 == null) return 0.0;
        
        String normalized1 = name1.toLowerCase().replaceAll("[^a-zA-Zа-яё0-9\\s]", "").replaceAll("\\s+", " ").trim();
        String normalized2 = name2.toLowerCase().replaceAll("[^a-zA-Zа-яё0-9\\s]", "").replaceAll("\\s+", " ").trim();
        
        if (normalized1.equals(normalized2)) return 1.0;
        
        // Simple token-based similarity for company names
        // Use HashSet to handle duplicate tokens gracefully
        Set<String> tokens1 = new HashSet<>(Arrays.asList(normalized1.split("\\s+")));
        Set<String> tokens2 = new HashSet<>(Arrays.asList(normalized2.split("\\s+")));
        
        Set<String> intersection = new HashSet<>(tokens1);
        intersection.retainAll(tokens2);
        
        Set<String> union = new HashSet<>(tokens1);
        union.addAll(tokens2);
        
        return union.isEmpty() ? 0.0 : (double) intersection.size() / union.size();
    }
    
    /**
     * Returns a summary of all payment groups with their status and classification
     */
    public Map<String, Object> getPaymentGroupsSummary() {
        Map<String, Object> summary = new HashMap<>();
        
        // Get counts by classification
        long directSales = paymentGroupRepository.findByClassification(PaymentClassification.DIRECT_SALE).size();
        long prepayments = paymentGroupRepository.findByClassification(PaymentClassification.PREPAYMENT).size();
        long finalPayments = paymentGroupRepository.findByClassification(PaymentClassification.FINAL_PAYMENT).size();
        
        summary.put("directSales", directSales);
        summary.put("prepayments", prepayments);
        summary.put("finalPayments", finalPayments);
        summary.put("total", directSales + prepayments + finalPayments);
        
        // Get high confidence matches
        List<PaymentGroup> highConfidenceMatches = paymentGroupRepository.findHighConfidenceMatches(0.8);
        summary.put("highConfidenceMatches", highConfidenceMatches.size());
        
        return summary;
    }
    
    /**
     * Gets payment groups filtered by classification type
     */
    public List<PaymentGroup> getPaymentGroupsByClassification(PaymentClassification classification) {
        return paymentGroupRepository.findByClassification(classification);
    }
    
    /**
     * Returns all payment groups
     */
    public List<PaymentGroup> getAllPaymentGroups() {
        try {
            List<PaymentGroup> groups = paymentGroupRepository.findAll();
            
            // Force load lazy relationships to prevent serialization issues
            for (PaymentGroup group : groups) {
                // Access the collections to force lazy loading
                if (group.getTransactions() != null) {
                    group.getTransactions().size(); // Force load
                }
                if (group.getInvoices() != null) {
                    group.getInvoices().size(); // Force load
                }
            }
            
            return groups;
        } catch (Exception e) {
            log.error("Error loading payment groups: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * Returns a payment group by ID
     */
    public Optional<PaymentGroup> getPaymentGroupById(Long id) {
        return paymentGroupRepository.findById(id);
    }

    /**
     * Returns payment groups with confidence score above minConfidence
     */
    public List<PaymentGroup> getHighConfidencePaymentGroups(Double minConfidence) {
        return paymentGroupRepository.findHighConfidenceMatches(minConfidence);
    }
} 