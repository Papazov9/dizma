package com.dizma.matcher.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonBackReference;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "invoice_records")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class InvoiceRecord {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "invoice_number", length = 100)
    private String invoiceNumber;
    
    @Column(name = "store_location", length = 100)
    private String storeLocation; // determined from invoice number range
    
    @Column(nullable = false)
    private BigDecimal amount;
    
    @Column(name = "invoice_date")
    private LocalDate invoiceDate;

    @Column(name = "matched")
    private boolean matched = false; // indicates if this invoice has been matched
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_group_id")
    @JsonBackReference("paymentGroup-invoices")
    private PaymentGroup paymentGroup;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "classification")
    private PaymentClassification classification;
    
    @Column(name = "order_number", length = 100)
    private String orderNumber;
    
    @Column(name = "expedition_note", length = 100)
    private String expeditionNote;
    
    @Column(name = "confidence_score")
    private Double confidenceScore;
    
    @Column(name = "has_metadata")
    private boolean hasMetadata = false;
    
    @Column(name = "scenario_code", length = 50)
    private String scenarioCode;
    
    @Column(name = "client_name", length = 200)
    private String clientName;
} 