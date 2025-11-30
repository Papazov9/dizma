package com.dizma.matcher.repository;

import com.dizma.matcher.model.BankTransaction;
import com.dizma.matcher.model.PaymentClassification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface BankTransactionRepository extends JpaRepository<BankTransaction, Long> {
    
    List<BankTransaction> findByTypeAndPosMatchOrderByTransactionDateDesc(String type, boolean posMatch);
    
    @Query("SELECT bt FROM BankTransaction bt WHERE bt.matched = false AND bt.type = 'K' " +
           "AND bt.amount > 0 AND (bt.description NOT LIKE '%Такса%')")
    List<BankTransaction> findUnmatchedTransactions();
    
    @Query("SELECT bt FROM BankTransaction bt WHERE bt.matched = false AND bt.type = 'K' " +
           "AND bt.amount > 0 AND bt.description LIKE %:keyword%")
    List<BankTransaction> findUnmatchedTransactionsByKeyword(@Param("keyword") String keyword);
    
    @Query("SELECT bt FROM BankTransaction bt WHERE bt.matched = false AND bt.type = 'K' " +
           "AND bt.amount BETWEEN :minAmount AND :maxAmount " +
           "AND bt.transactionDate BETWEEN :startDate AND :endDate")
    List<BankTransaction> findUnmatchedTransactionsInAmountAndDateRange(
            @Param("minAmount") BigDecimal minAmount,
            @Param("maxAmount") BigDecimal maxAmount,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT bt FROM BankTransaction bt WHERE bt.paymentGroup IS NOT NULL " +
           "AND bt.paymentGroup.id = :paymentGroupId")
    List<BankTransaction> findByPaymentGroupId(@Param("paymentGroupId") Long paymentGroupId);
    
    List<BankTransaction> findByClassification(PaymentClassification classification);
} 