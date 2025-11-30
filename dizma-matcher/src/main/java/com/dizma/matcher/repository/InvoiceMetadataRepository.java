package com.dizma.matcher.repository;

import com.dizma.matcher.model.InvoiceMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceMetadataRepository extends JpaRepository<InvoiceMetadata, Long> {
    
    Optional<InvoiceMetadata> findByInvoiceNumber(String invoiceNumber);
    
    List<InvoiceMetadata> findByProcessedFalse();
    
    List<InvoiceMetadata> findByOrderNumber(String orderNumber);
    
    /**
     * Find the first metadata record by order number - useful for comprehensive matching
     */
    @Query("SELECT m FROM InvoiceMetadata m WHERE m.orderNumber = :orderNumber ORDER BY m.id ASC")
    Optional<InvoiceMetadata> findFirstByOrderNumber(@Param("orderNumber") String orderNumber);
    
    List<InvoiceMetadata> findByExpeditionNote(String expeditionNote);

    List<InvoiceMetadata> findByProcessed(boolean processed);
} 