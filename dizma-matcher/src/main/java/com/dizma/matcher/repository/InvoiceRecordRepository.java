package com.dizma.matcher.repository;

import com.dizma.matcher.model.InvoiceRecord;
import com.dizma.matcher.model.PaymentClassification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRecordRepository extends JpaRepository<InvoiceRecord, Long> {
    
    List<InvoiceRecord> findAllByOrderByInvoiceDateDesc();
    
    @Query("SELECT ir FROM InvoiceRecord ir WHERE ir.matched = false")
    List<InvoiceRecord> findUnmatchedInvoiceRecords();
    
    @Query("SELECT ir FROM InvoiceRecord ir WHERE ir.matched = false " +
           "AND ir.amount BETWEEN :minAmount AND :maxAmount " +
           "AND ir.invoiceDate BETWEEN :startDate AND :endDate")
    List<InvoiceRecord> findUnmatchedInvoicesInAmountAndDateRange(
            @Param("minAmount") BigDecimal minAmount,
            @Param("maxAmount") BigDecimal maxAmount,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
    
    List<InvoiceRecord> findByInvoiceNumber(String invoiceNumber);
    
    List<InvoiceRecord> findByOrderNumber(String orderNumber);
    
    List<InvoiceRecord> findByExpeditionNote(String expeditionNote);
    
    List<InvoiceRecord> findByStoreLocation(String storeLocation);
    
    @Query("SELECT ir FROM InvoiceRecord ir WHERE ir.paymentGroup IS NOT NULL " +
           "AND ir.paymentGroup.id = :paymentGroupId")
    List<InvoiceRecord> findByPaymentGroupId(@Param("paymentGroupId") Long paymentGroupId);
    
    List<InvoiceRecord> findByClassification(PaymentClassification classification);
    
    @Query("SELECT ir FROM InvoiceRecord ir WHERE ir.hasMetadata = true")
    List<InvoiceRecord> findAllWithMetadata();
} 