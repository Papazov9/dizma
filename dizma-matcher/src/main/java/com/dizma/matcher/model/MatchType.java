package com.dizma.matcher.model;

/**
 * The type of match that was found between a transaction and invoice.
 * Enhanced for new business-rule-based matching architecture.
 */
public enum MatchType {
    // Legacy types (still supported for backward compatibility)
    EXACT,          // Exact match on amount, date, and store
    CLOSE_DATE,     // Match on amount but date is within tolerance
    PARTIAL_AMOUNT, // Partial payment or multi-invoice payment
    SUGGESTED,      // Not automatically matched but suggested based on other criteria
    
    // New business-rule-based types
    SINGLE_INVOICE, // One transaction matches one invoice
    MULTI_INVOICE,  // One transaction matches multiple invoices
    PREPAYMENT,     // Prepayment scenario (C1)
    FINAL_PAYMENT,  // Final payment scenario (C2)
    DIRECT_SALE     // Direct sale scenario (D1)
} 