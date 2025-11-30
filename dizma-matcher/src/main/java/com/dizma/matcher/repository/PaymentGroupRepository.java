package com.dizma.matcher.repository;

import com.dizma.matcher.model.PaymentClassification;
import com.dizma.matcher.model.PaymentGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentGroupRepository extends JpaRepository<PaymentGroup, Long> {
    
    List<PaymentGroup> findByClassification(PaymentClassification classification);
    
    List<PaymentGroup> findByScenarioCode(String scenarioCode);
    
    @Query("SELECT pg FROM PaymentGroup pg WHERE pg.confidenceScore >= :minConfidence ORDER BY pg.createdAt DESC")
    List<PaymentGroup> findHighConfidenceMatches(Double minConfidence);
    
    @Query("SELECT pg FROM PaymentGroup pg JOIN pg.invoices i WHERE i.invoiceNumber = :invoiceNumber")
    List<PaymentGroup> findByInvoiceNumber(String invoiceNumber);
    
    @Query("SELECT pg FROM PaymentGroup pg JOIN pg.invoices i WHERE i.orderNumber = :orderNumber")
    List<PaymentGroup> findByOrderNumber(String orderNumber);
} 