package com.dizma.matcher.dto;

import com.dizma.matcher.model.PaymentClassification;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentGroupDto {
    
    private Long id;
    private String scenarioCode;
    private String clientName;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
    private PaymentClassification classification;
    private Double confidenceScore;
    private String matchStatus; // "MATCHED", "UNMATCHED", "PARTIAL"
    private List<TransactionDto> transactions;
    private List<InvoiceDto> invoices;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransactionDto {
        private Long id;
        private LocalDateTime transactionDate;
        private String referenceCode;
        private BigDecimal amount;
        private String description;
        private String type;
        private Boolean posMatch;
        private PaymentClassification classification;
        private String storeLocation;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceDto {
        private Long id;
        private String invoiceNumber;
        private String storeLocation;
        private BigDecimal amount;
        private LocalDateTime invoiceDate;
        private String expeditionNote;
        private String orderNumber;
        private PaymentClassification classification;
        private Boolean hasMetadata;
    }
} 