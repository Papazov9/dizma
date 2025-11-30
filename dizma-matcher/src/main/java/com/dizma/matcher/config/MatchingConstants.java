package com.dizma.matcher.config;

import java.math.BigDecimal;

/**
 * Constants for matching algorithms across all services
 */
public final class MatchingConstants {
    
    private MatchingConstants() {
        // Utility class - prevent instantiation
    }
    
    /**
     * Amount tolerance for matching transactions to invoices
     * Set to 1.00 BGN to handle minor discrepancies in amounts
     */
    public static final BigDecimal AMOUNT_TOLERANCE = new BigDecimal("1.00");
    
    /**
     * Date tolerance in days for matching transactions to invoices
     * Extended to 35 days to handle month-end scenarios where invoices 
     * from previous month may be paid in the following month
     */
    public static final long DATE_TOLERANCE_DAYS = 35;
    
    /**
     * Minimum confidence score for automatic matching
     */
    public static final double MIN_AUTO_MATCH_CONFIDENCE = 0.8;
    
    /**
     * Minimum confidence score for suggested matches
     */
    public static final double MIN_SUGGESTION_CONFIDENCE = 0.6;
    
    /**
     * Minimum amount for multi-invoice payment consideration
     */
    public static final BigDecimal MIN_MULTI_INVOICE_AMOUNT = new BigDecimal("100.00");
    
    /**
     * REMOVED: Minimum amount for multi-payment invoice consideration
     * This constant was removed per accountant confirmation that multiple transactions
     * cannot pay for a single invoice - only the reverse is possible.
     */
    // public static final BigDecimal MIN_MULTI_PAYMENT_AMOUNT = new BigDecimal("500.00");
} 