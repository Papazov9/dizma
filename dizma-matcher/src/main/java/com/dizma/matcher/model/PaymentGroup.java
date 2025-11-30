package com.dizma.matcher.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "payment_groups")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class PaymentGroup {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "scenario_code", length = 10)
    private String scenarioCode;  // From metadata file (e.g. C5, D1)
    
    @Column(name = "client_name", length = 255)
    private String clientName;
    
    @Column(name = "total_amount")
    private BigDecimal totalAmount;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @OneToMany(mappedBy = "paymentGroup", cascade = CascadeType.ALL)
    @JsonManagedReference("paymentGroup-transactions")
    private List<BankTransaction> transactions = new ArrayList<>();
    
    @OneToMany(mappedBy = "paymentGroup", cascade = CascadeType.ALL)
    @JsonManagedReference("paymentGroup-invoices")
    private List<InvoiceRecord> invoices = new ArrayList<>();
    
    @Enumerated(EnumType.STRING)
    @Column(name = "classification")
    private PaymentClassification classification; // DIRECT_SALE, PREPAYMENT, FINAL_PAYMENT
    
    @Column(name = "confidence_score")
    private Double confidenceScore;
    
    @Column(name = "notes", length = 1000)
    private String notes;

    public PaymentClassification getPaymentClassification() {
        return this.classification;
    }

    /**
     * Returns the store location for this payment group. Tries transactions first, then invoices, then returns 'UNKNOWN'.
     */
    public String getStoreLocation() {
        if (transactions != null && !transactions.isEmpty()) {
            for (BankTransaction tx : transactions) {
                if (tx.getStoreLocation() != null && !tx.getStoreLocation().isEmpty() && !"UNKNOWN".equals(tx.getStoreLocation())) {
                    return tx.getStoreLocation();
                }
            }
        }
        if (invoices != null && !invoices.isEmpty()) {
            for (InvoiceRecord inv : invoices) {
                if (inv.getStoreLocation() != null && !inv.getStoreLocation().isEmpty() && !"UNKNOWN".equals(inv.getStoreLocation())) {
                    return inv.getStoreLocation();
                }
            }
        }
        return "UNKNOWN";
    }
} 