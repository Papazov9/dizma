package com.dizma.matcher.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLog {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, length = 50)
    private String action; // CREATE, UPDATE, DELETE, MATCH, UNMATCH, FILE_UPLOAD
    
    @Column(name = "entity_type", nullable = false, length = 50)
    private String entityType; // BankTransaction, InvoiceRecord, PaymentGroup, etc.
    
    @Column(name = "entity_id")
    private Long entityId;
    
    @Column(name = "user_id", length = 100)
    private String userId; // Username from security context
    
    @Column(nullable = false)
    private LocalDateTime timestamp;
    
    @Column(length = 1000)
    private String description; // Human-readable description of the change
    
    @Column(name = "old_value", columnDefinition = "TEXT")
    private String oldValue; // JSON representation of old state
    
    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue; // JSON representation of new state
    
    @Column(name = "ip_address", length = 45)
    private String ipAddress;
    
    @Column(name = "user_agent", length = 500)
    private String userAgent;
    
    @PrePersist
    protected void onCreate() {
        timestamp = LocalDateTime.now();
    }
} 