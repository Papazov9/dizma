package com.dizma.matcher.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Comprehensive match DTO that provides all data needed for the frontend 4-section display
 * with multi-invoice support, confidence indicators, and scenario information.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComprehensiveMatchDto {
    private Long matchId;
    private String storeLocation;
    private Double confidenceScore;
    private String confidenceLevel; // HIGH, MEDIUM, LOW
    
    // Multi-invoice information
    private MultiInvoiceInfo multiInvoiceInfo;
    
    // Match indicators
    private MatchIndicators matchIndicators;
    
    // Scenario information
    private ScenarioInfo scenarioInfo;
    
    // Bank section (single - one payment)
    private BankSection bankSection;
    
    // Invoice sections (array - can be multiple invoices)
    private List<InvoiceSection> invoiceSections;
    
    // Order sections (array - can be multiple orders)
    private List<OrderSection> orderSections;
    
    // Expedition sections (array - can be multiple expeditions)
    private List<ExpeditionSection> expeditionSections;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MultiInvoiceInfo {
        private boolean isMultiInvoice;
        private int invoiceCount;
        private BigDecimal totalInvoiceAmount;
        private BigDecimal amountDifference;
        private String paymentType;
        private Set<String> storesInvolved;
        private boolean allSameStore;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MatchIndicators {
        private boolean amountMatch;
        private boolean clientNameMatch;
        private boolean dateProximity;
        private boolean invoiceNumberMatch;
        private boolean storeLocationMatch;
        private boolean multiInvoiceAmountMatch;
        private boolean allInvoicesSameStore;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceSection {
        private String invoiceNumber;
        private LocalDateTime invoiceDate;
        private BigDecimal amount;
        private String paymentType;
        private String orderNumber;
        private String clientName;
        private String storeName;
        private String expeditionNote;
        private int sequenceInPayment;
        private double percentOfTotal;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderSection {
        private String documentNumber;
        private LocalDateTime documentDate;
        private BigDecimal amount;
        private String contractorId;
        private String contractorName;
        private String remarks;
        private String warehouseCode;
        private String warehouseName;
        private String scenarioCode;
        private String clientName;
        private boolean hasMetadata;
        private List<String> relatedInvoices;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExpeditionSection {
        private String documentNumber;
        private LocalDateTime documentDate;
        private BigDecimal amount;
        private String contractorName;
        private String expeditionNote;
        private String source;
        private String warehouseName;
        private boolean hasMetadata;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScenarioInfo {
        private String code;
        private String description;
        private String category;
        private String badgeColor;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BankSection {
        private String storeName;
        private LocalDateTime transactionDate;
        private BigDecimal bankAmount;
        private String beneficiary;
        private String paymentReference;
        private String referenceCode;
        private String description;
    }
} 