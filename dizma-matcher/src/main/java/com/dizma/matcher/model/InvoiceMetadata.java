package com.dizma.matcher.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "invoice_metadata")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceMetadata {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "invoice_number", length = 100)
    private String invoiceNumber;
    
    @Column(name = "order_number", length = 100)
    private String orderNumber;
    
    @Column(name = "expedition_note", length = 500)
    private String expeditionNote;
    
    @Column(name = "client_name", length = 255)
    private String clientName;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "status", length = 100)
    private String status;

    @Column(name = "contractor_code", length = 500)
    private String contractorCode;
    
    @Column(name = "warehouse_code", length = 10)
    private String warehouseCode;
    
    @Column(name = "warehouse_name", length = 100)
    private String warehouseName;
    
    @Column(name = "additional_context", length = 1000)
    private String additionalContext;
    
    @Column(name = "metadata_date")
    private LocalDate metadataDate;
    
    @Column(name = "processed")
    private boolean processed = false;
    
    @Column(name = "source", length = 255)
    private String source; // filename or data source
} 