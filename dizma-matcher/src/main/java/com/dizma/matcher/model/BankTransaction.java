package com.dizma.matcher.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bank_transactions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class BankTransaction {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private LocalDateTime transactionDate;
    
    @Column(name = "reference_code")
    private String referenceCode;
    
    @Column(nullable = false)
    private BigDecimal amount;
    
    @Column(length = 1000)
    private String description;
    
    @Column(length = 1)
    private String type; // "K" or "D"
    
    @Column(length = 100)
    private String source;
    
    @Column(name = "pos_match")
    private boolean posMatch; // true if description contains "POS" or "ПОС"
    
    @Column(name = "matched")
    private boolean matched = false; // indicates if this transaction has been matched
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_group_id")
    @JsonBackReference("paymentGroup-transactions")
    private PaymentGroup paymentGroup;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "classification")
    private PaymentClassification classification;
    
    @Column(name = "confidence_score")
    private Double confidenceScore;
    
    @Column(name = "match_notes", length = 500)
    private String matchNotes;
    
    @Column(name = "store_location", length = 100)
    private String storeLocation;
    
    @Column(name = "invoice_number", length = 50)
    private String invoiceNumber; // Extracted from payment details
} 