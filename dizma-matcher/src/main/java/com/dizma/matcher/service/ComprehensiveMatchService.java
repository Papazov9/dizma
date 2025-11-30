package com.dizma.matcher.service;

import com.dizma.matcher.dto.ComprehensiveMatchDto;
import com.dizma.matcher.dto.ComprehensiveMatchDto.*;
import com.dizma.matcher.model.*;
import com.dizma.matcher.repository.InvoiceMetadataRepository;
import com.dizma.matcher.util.ScenarioCodeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service to build comprehensive match DTOs from payment groups.
 * Provides all data needed for the frontend 4-section display.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ComprehensiveMatchService {
    
    private final PaymentGroupService paymentGroupService;
    private final InvoiceMetadataRepository metadataRepository;
    
    /**
     * Get all payment groups as comprehensive match DTOs.
     */
    public List<ComprehensiveMatchDto> getAllComprehensiveMatches() {
        try {
            List<PaymentGroup> paymentGroups = paymentGroupService.getAllPaymentGroups();
            log.info("Processing {} payment groups for comprehensive matching", paymentGroups.size());
            
            List<ComprehensiveMatchDto> results = new ArrayList<>();
            int errorCount = 0;
            
            for (PaymentGroup group : paymentGroups) {
                try {
                    ComprehensiveMatchDto dto = buildComprehensiveMatch(group);
                    if (dto != null) {
                        results.add(dto);
                    }
                } catch (Exception e) {
                    log.warn("Failed to build comprehensive match for payment group {}: {}", 
                             group.getId(), e.getMessage());
                    errorCount++;
                    // Continue processing other groups
                }
            }
            
            if (errorCount > 0) {
                log.warn("Encountered {} errors while building comprehensive matches, returned {} successful matches", 
                         errorCount, results.size());
            }
            
            return results;
            
        } catch (Exception e) {
            log.error("Critical error in getAllComprehensiveMatches: {}", e.getMessage(), e);
            return new ArrayList<>(); // Return empty list instead of throwing
        }
    }
    
    /**
     * Build a comprehensive match DTO from a payment group.
     */
    public ComprehensiveMatchDto buildComprehensiveMatch(PaymentGroup group) {
        if (group.getTransactions().isEmpty() || group.getInvoices().isEmpty()) {
            return null;
        }
        
        BankTransaction primaryTransaction = group.getTransactions().get(0);
        List<InvoiceRecord> invoices = group.getInvoices();
        
        // Calculate multi-invoice info
        MultiInvoiceInfo multiInvoiceInfo = buildMultiInvoiceInfo(primaryTransaction, invoices);
        
        // Calculate match indicators
        MatchIndicators matchIndicators = buildMatchIndicators(primaryTransaction, invoices);
        
        // Get scenario info
        ScenarioInfo scenarioInfo = ScenarioCodeMapper.getScenarioInfo(group.getScenarioCode());
        
        // Build sections
        BankSection bankSection = buildBankSection(primaryTransaction);
        List<InvoiceSection> invoiceSections = buildInvoiceSections(invoices, primaryTransaction.getAmount());
        List<OrderSection> orderSections = buildOrderSections(invoices);
        List<ExpeditionSection> expeditionSections = buildExpeditionSections(invoices);
        
        // Determine confidence level
        Double confidenceScore = group.getConfidenceScore() != null ? group.getConfidenceScore() : 75.0;
        String confidenceLevel = confidenceScore >= 80 ? "HIGH" : (confidenceScore >= 60 ? "MEDIUM" : "LOW");
        
        // Determine store location
        String storeLocation = determineStoreLocation(primaryTransaction, invoices);
        
        return ComprehensiveMatchDto.builder()
                .matchId(group.getId())
                .storeLocation(storeLocation)
                .confidenceScore(confidenceScore)
                .confidenceLevel(confidenceLevel)
                .multiInvoiceInfo(multiInvoiceInfo)
                .matchIndicators(matchIndicators)
                .scenarioInfo(scenarioInfo)
                .bankSection(bankSection)
                .invoiceSections(invoiceSections)
                .orderSections(orderSections)
                .expeditionSections(expeditionSections)
                .build();
    }
    
    private MultiInvoiceInfo buildMultiInvoiceInfo(BankTransaction transaction, List<InvoiceRecord> invoices) {
        boolean isMultiInvoice = invoices.size() > 1;
        BigDecimal totalInvoiceAmount = invoices.stream()
                .map(InvoiceRecord::getAmount)
                .filter(Objects::nonNull) // Add null safety
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        Set<String> storesInvolved = invoices.stream()
                .map(InvoiceRecord::getStoreLocation)
                .filter(Objects::nonNull)
                .filter(store -> !store.isEmpty()) // Filter empty strings too
                .collect(Collectors.toSet());
        
        // Ensure we always have at least one store to avoid empty set issues
        if (storesInvolved.isEmpty()) {
            storesInvolved = Set.of("UNKNOWN");
        }
        
        boolean allSameStore = storesInvolved.size() <= 1;
        
        return MultiInvoiceInfo.builder()
                .isMultiInvoice(isMultiInvoice)
                .invoiceCount(invoices.size())
                .totalInvoiceAmount(totalInvoiceAmount != null ? totalInvoiceAmount : BigDecimal.ZERO)
                .amountDifference(transaction.getAmount() != null && totalInvoiceAmount != null ? 
                    transaction.getAmount().subtract(totalInvoiceAmount) : BigDecimal.ZERO)
                .paymentType(isMultiInvoice ? "Multi-invoice payment" : "Single invoice payment")
                .storesInvolved(storesInvolved)
                .allSameStore(allSameStore)
                .build();
    }
    
    private MatchIndicators buildMatchIndicators(BankTransaction transaction, List<InvoiceRecord> invoices) {
        BigDecimal totalInvoiceAmount = invoices.stream()
                .map(InvoiceRecord::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        boolean amountMatch = transaction.getAmount().subtract(totalInvoiceAmount).abs()
                .compareTo(new BigDecimal("1.00")) <= 0;
        
        // Check if any invoice number appears in transaction description
        boolean invoiceNumberMatch = invoices.stream()
                .anyMatch(inv -> inv.getInvoiceNumber() != null && 
                        transaction.getDescription() != null &&
                        transaction.getDescription().contains(inv.getInvoiceNumber()));
        
        // Check store consistency
        Set<String> invoiceStores = invoices.stream()
                .map(InvoiceRecord::getStoreLocation)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        
        boolean storeMatch = invoiceStores.size() == 1 && 
                transaction.getStoreLocation() != null &&
                invoiceStores.contains(transaction.getStoreLocation());
        
        return MatchIndicators.builder()
                .amountMatch(amountMatch)
                .clientNameMatch(true) // TODO: Implement proper client name matching
                .dateProximity(true) // Already validated during matching
                .invoiceNumberMatch(invoiceNumberMatch)
                .storeLocationMatch(storeMatch)
                .multiInvoiceAmountMatch(amountMatch)
                .allInvoicesSameStore(invoiceStores.size() <= 1)
                .build();
    }
    
    private BankSection buildBankSection(BankTransaction transaction) {
        return BankSection.builder()
                .storeName(transaction.getStoreLocation() != null ? transaction.getStoreLocation() : "UNKNOWN")
                .transactionDate(transaction.getTransactionDate())
                .bankAmount(transaction.getAmount())
                .beneficiary("ТИ БИ АЙ БАНК ЕАД") // TODO: Extract from transaction
                .paymentReference(transaction.getDescription() != null ? transaction.getDescription() : "")
                .referenceCode(transaction.getReferenceCode() != null ? transaction.getReferenceCode() : "")
                .description(transaction.getDescription() != null ? transaction.getDescription() : "")
                .build();
    }
    
    private List<InvoiceSection> buildInvoiceSections(List<InvoiceRecord> invoices, BigDecimal totalAmount) {
        List<InvoiceSection> sections = new ArrayList<>();
        int sequence = 1;
        
        for (InvoiceRecord invoice : invoices) {
            double percentOfTotal = totalAmount.compareTo(BigDecimal.ZERO) > 0 ?
                    invoice.getAmount().divide(totalAmount, 2, BigDecimal.ROUND_HALF_UP).doubleValue() * 100 : 0;
            
            InvoiceSection section = InvoiceSection.builder()
                    .invoiceNumber(invoice.getInvoiceNumber())
                    .invoiceDate(invoice.getInvoiceDate().atStartOfDay())
                    .amount(invoice.getAmount())
                    .paymentType("Платежно нареждане") // Default
                    .orderNumber(invoice.getOrderNumber())
                    .clientName(invoice.getClientName() != null ? invoice.getClientName() : "")
                    .storeName(invoice.getStoreLocation() != null ? invoice.getStoreLocation() : "UNKNOWN")
                    .expeditionNote(invoice.getExpeditionNote())
                    .sequenceInPayment(sequence++)
                    .percentOfTotal(percentOfTotal)
                    .build();
            
            sections.add(section);
        }
        
        return sections;
    }
    
    private List<OrderSection> buildOrderSections(List<InvoiceRecord> invoices) {
        List<OrderSection> sections = new ArrayList<>();
        
        // Group invoices by order number
        Map<String, List<InvoiceRecord>> invoicesByOrder = invoices.stream()
                .filter(inv -> inv.getOrderNumber() != null && !inv.getOrderNumber().isEmpty())
                .collect(Collectors.groupingBy(InvoiceRecord::getOrderNumber));
        
        for (Map.Entry<String, List<InvoiceRecord>> entry : invoicesByOrder.entrySet()) {
            String orderNumber = entry.getKey();
            List<InvoiceRecord> orderInvoices = entry.getValue();
            
            // Try to find metadata for this order
            Optional<InvoiceMetadata> metadata = metadataRepository.findFirstByOrderNumber(orderNumber);
            
            BigDecimal orderAmount = orderInvoices.stream()
                    .map(InvoiceRecord::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            List<String> relatedInvoiceNumbers = orderInvoices.stream()
                    .map(InvoiceRecord::getInvoiceNumber)
                    .collect(Collectors.toList());
            
            OrderSection section = OrderSection.builder()
                    .documentNumber(orderNumber)
                    .documentDate(orderInvoices.get(0).getInvoiceDate().atStartOfDay())
                    .amount(orderAmount)
                    .contractorName(metadata.map(InvoiceMetadata::getClientName).orElse(""))
                    .remarks(metadata.map(InvoiceMetadata::getAdditionalContext).orElse(""))
                    .warehouseCode(metadata.map(InvoiceMetadata::getWarehouseCode).orElse(""))
                    .warehouseName(metadata.map(InvoiceMetadata::getWarehouseName).orElse(""))
                    .scenarioCode(orderInvoices.get(0).getScenarioCode())
                    .clientName(orderInvoices.get(0).getClientName())
                    .hasMetadata(metadata.isPresent())
                    .relatedInvoices(relatedInvoiceNumbers)
                    .build();
            
            sections.add(section);
        }
        
        return sections;
    }
    
    private List<ExpeditionSection> buildExpeditionSections(List<InvoiceRecord> invoices) {
        List<ExpeditionSection> sections = new ArrayList<>();
        
        for (InvoiceRecord invoice : invoices) {
            if (invoice.getExpeditionNote() != null && !invoice.getExpeditionNote().isEmpty()) {
                // Try to find metadata for additional expedition details
                Optional<InvoiceMetadata> metadata = invoice.getOrderNumber() != null ?
                        metadataRepository.findFirstByOrderNumber(invoice.getOrderNumber()) :
                        Optional.empty();
                
                ExpeditionSection section = ExpeditionSection.builder()
                        .documentNumber(invoice.getOrderNumber() != null ? invoice.getOrderNumber() : invoice.getInvoiceNumber())
                        .documentDate(invoice.getInvoiceDate().atStartOfDay())
                        .amount(invoice.getAmount())
                        .contractorName(invoice.getClientName() != null ? invoice.getClientName() : "")
                        .expeditionNote(invoice.getExpeditionNote())
                        .source(metadata.map(InvoiceMetadata::getSource).orElse(""))
                        .warehouseName(metadata.map(InvoiceMetadata::getWarehouseName).orElse(invoice.getStoreLocation()))
                        .hasMetadata(metadata.isPresent())
                        .build();
                
                sections.add(section);
            }
        }
        
        return sections;
    }
    
    private String determineStoreLocation(BankTransaction transaction, List<InvoiceRecord> invoices) {
        // First try transaction store location
        if (transaction.getStoreLocation() != null && !"UNKNOWN".equals(transaction.getStoreLocation())) {
            return transaction.getStoreLocation();
        }
        
        // Then try to get from invoices
        return invoices.stream()
                .map(InvoiceRecord::getStoreLocation)
                .filter(store -> store != null && !"UNKNOWN".equals(store))
                .findFirst()
                .orElse("UNKNOWN");
    }
} 