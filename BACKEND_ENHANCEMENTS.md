# Dizma Matcher Backend Enhancement Roadmap

## Phase 1: Enhanced Matching Logic (2-3 weeks)

### Fuzzy String Matching Service
```java
@Service
@Component
public class FuzzyMatchingService {
    
    private static final double SIMILARITY_THRESHOLD = 0.8;
    
    public double calculateDescriptionSimilarity(String desc1, String desc2) {
        // Implement Levenshtein distance with Bulgarian language considerations
        return LevenshteinDistance.apply(normalize(desc1), normalize(desc2));
    }
    
    public double calculateClientNameSimilarity(String name1, String name2) {
        // Handle Bulgarian business name variations (ООД, ЕООД, АД, etc.)
        return JaroWinklerDistance.apply(normalizeBusinessName(name1), normalizeBusinessName(name2));
    }
    
    private String normalize(String text) {
        // Remove special characters, normalize case, handle Bulgarian characters
        return text.toLowerCase()
                  .replaceAll("[^а-яa-z0-9\\s]", "")
                  .replaceAll("\\s+", " ")
                  .trim();
    }
    
    private String normalizeBusinessName(String name) {
        // Remove legal suffixes (ООД, ЕООД, АД, ЕТ, etc.)
        return name.replaceAll("\\b(ООД|ЕООД|АД|ЕТ|СД)\\b", "").trim();
    }
}
```

### Machine Learning Integration
```java
@Service
public class MLMatchingService {
    
    public double calculateMLConfidence(BankTransaction transaction, InvoiceRecord invoice) {
        MatchFeatures features = extractFeatures(transaction, invoice);
        return trainedModel.predict(features);
    }
    
    private MatchFeatures extractFeatures(BankTransaction tx, InvoiceRecord inv) {
        return MatchFeatures.builder()
            .amountDifference(tx.getAmount().subtract(inv.getAmount()).abs())
            .daysDifference(ChronoUnit.DAYS.between(tx.getTransactionDate().toLocalDate(), inv.getInvoiceDate()))
            .storeMatch(tx.getStoreLocation().equals(inv.getStoreLocation()) ? 1.0 : 0.0)
            .posMatch(tx.isPosMatch() ? 1.0 : 0.0)
            .hasExpeditionNote(inv.getExpeditionNote() != null ? 1.0 : 0.0)
            .hasMetadata(inv.isHasMetadata() ? 1.0 : 0.0)
            .descriptionSimilarity(fuzzyMatchingService.calculateDescriptionSimilarity(
                tx.getDescription(), inv.getInvoiceNumber()))
            .build();
    }
}
```

## Phase 2: Data Quality & Validation (1-2 weeks)

### Comprehensive Data Validation
```java
@Component
public class DataQualityService {
    
    @EventListener
    public void validateOnUpload(FileUploadEvent event) {
        ValidationResult result = switch (event.getFileType()) {
            case BANK_STATEMENT -> validateBankTransactions(event.getTransactions());
            case INVOICE_REPORT -> validateInvoiceRecords(event.getInvoices());
            case METADATA -> validateMetadata(event.getMetadata());
        };
        
        if (!result.isValid()) {
            throw new DataValidationException(result.getErrors());
        }
    }
    
    public ValidationResult validateBankTransactions(List<BankTransaction> transactions) {
        return ValidationResult.builder()
            .addErrors(checkForDuplicates(transactions))
            .addErrors(validateAmounts(transactions))
            .addErrors(validateDates(transactions))
            .addErrors(validateReferenceCodes(transactions))
            .build();
    }
    
    private List<String> checkForDuplicates(List<BankTransaction> transactions) {
        Map<String, Long> duplicates = transactions.stream()
            .collect(Collectors.groupingBy(
                tx -> tx.getReferenceCode() + tx.getAmount() + tx.getTransactionDate(),
                Collectors.counting()))
            .entrySet().stream()
            .filter(entry -> entry.getValue() > 1)
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
            
        return duplicates.isEmpty() ? List.of() : 
            List.of("Found " + duplicates.size() + " duplicate transactions");
    }
}
```

### Cross-Upload Duplicate Detection
```java
@Service
public class DuplicateDetectionService {
    
    public List<BankTransaction> findPotentialDuplicates(List<BankTransaction> newTransactions) {
        return newTransactions.stream()
            .filter(this::isPotentialDuplicate)
            .collect(Collectors.toList());
    }
    
    private boolean isPotentialDuplicate(BankTransaction transaction) {
        return bankTransactionRepository.existsByReferenceCodeAndAmountAndTransactionDate(
            transaction.getReferenceCode(),
            transaction.getAmount(),
            transaction.getTransactionDate()
        );
    }
    
    @Transactional
    public void handleDuplicates(List<BankTransaction> duplicates, DuplicateAction action) {
        switch (action) {
            case SKIP -> log.info("Skipping {} duplicate transactions", duplicates.size());
            case MERGE -> mergeDuplicates(duplicates);
            case FORCE_IMPORT -> importWithDuplicateFlag(duplicates);
        }
    }
}
```

## Phase 3: Performance & Scalability (2-3 weeks)

### Caching Layer Implementation
```java
@Configuration
@EnableCaching
public class CacheConfig {
    
    @Bean
    public CacheManager cacheManager() {
        RedisCacheManager.Builder builder = RedisCacheManager
            .RedisCacheManagerBuilder
            .fromConnectionFactory(redisConnectionFactory())
            .cacheDefaults(cacheConfiguration());
        return builder.build();
    }
    
    private RedisCacheConfiguration cacheConfiguration() {
        return RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(30))
            .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
            .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(new GenericJackson2JsonRedisSerializer()));
    }
}

@Service
public class CachedMatchingService {
    
    @Cacheable(value = "suggestions", key = "#transactionId")
    public List<MatchSuggestion> getSuggestionsForTransaction(Long transactionId) {
        return matchingService.getSuggestedMatchesForTransaction(transactionId);
    }
    
    @Cacheable(value = "payment-groups", key = "#classification")
    public List<PaymentGroup> getPaymentGroupsByClassification(PaymentClassification classification) {
        return paymentGroupRepository.findByClassification(classification);
    }
}
```

### Spring Batch Integration
```java
@Configuration
@EnableBatchProcessing
public class BatchProcessingConfig {
    
    @Bean
    public Job processLargeFileJob() {
        return jobBuilderFactory.get("processLargeFileJob")
            .start(validateFileStep())
            .next(processTransactionsStep())
            .next(performMatchingStep())
            .build();
    }
    
    @Bean
    public Step processTransactionsStep() {
        return stepBuilderFactory.get("processTransactionsStep")
            .<BankTransaction, BankTransaction>chunk(1000)
            .reader(transactionReader())
            .processor(transactionProcessor())
            .writer(transactionWriter())
            .build();
    }
}
```

### Database Optimization
```sql
-- Add indexes for common query patterns
CREATE INDEX idx_bank_transactions_unmatched ON bank_transactions(matched, type, amount);
CREATE INDEX idx_bank_transactions_date_amount ON bank_transactions(transaction_date, amount);
CREATE INDEX idx_invoice_records_unmatched ON invoice_records(matched, amount, invoice_date);
CREATE INDEX idx_payment_groups_classification ON payment_groups(classification, created_at);
CREATE INDEX idx_bank_transactions_store_location ON bank_transactions(store_location);
```

## Phase 4: Advanced Business Logic (2 weeks)

### Transaction Splitting Support
```java
@Service
public class TransactionSplittingService {
    
    public List<PaymentGroup> handleSplitTransaction(BankTransaction transaction, 
                                                   List<InvoiceRecord> invoices) {
        BigDecimal remainingAmount = transaction.getAmount();
        List<PaymentGroup> groups = new ArrayList<>();
        
        for (InvoiceRecord invoice : invoices) {
            if (remainingAmount.compareTo(invoice.getAmount()) >= 0) {
                // Full payment for this invoice
                PaymentGroup group = paymentGroupService.createPaymentGroup(
                    List.of(createPartialTransaction(transaction, invoice.getAmount())),
                    List.of(invoice),
                    PaymentClassification.DIRECT_SALE,
                    null
                );
                groups.add(group);
                remainingAmount = remainingAmount.subtract(invoice.getAmount());
            } else if (remainingAmount.compareTo(BigDecimal.ZERO) > 0) {
                // Partial payment
                PaymentGroup group = paymentGroupService.createPaymentGroup(
                    List.of(createPartialTransaction(transaction, remainingAmount)),
                    List.of(invoice),
                    PaymentClassification.PREPAYMENT,
                    null
                );
                groups.add(group);
                break;
            }
        }
        
        return groups;
    }
}
```

### Refund & Reversal Handling
```java
@Service
public class RefundProcessingService {
    
    public void processRefundTransaction(BankTransaction refundTransaction) {
        // Find original transaction by reference or amount pattern
        Optional<BankTransaction> originalTx = findOriginalTransaction(refundTransaction);
        
        if (originalTx.isPresent()) {
            PaymentGroup originalGroup = originalTx.get().getPaymentGroup();
            if (originalGroup != null) {
                createRefundPaymentGroup(refundTransaction, originalGroup);
            }
        }
    }
    
    private Optional<BankTransaction> findOriginalTransaction(BankTransaction refund) {
        // Look for matching amount (opposite sign) within date range
        BigDecimal originalAmount = refund.getAmount().negate();
        LocalDateTime startDate = refund.getTransactionDate().minusDays(30);
        
        return bankTransactionRepository.findByAmountAndTransactionDateBetween(
            originalAmount, startDate, refund.getTransactionDate()
        ).stream().findFirst();
    }
}
```

## Phase 5: Integration & External Services (2-3 weeks)

### File Watching Service
```java
@Service
@Component
public class FileWatchingService {
    
    private final WatchService watchService;
    private final Map<WatchKey, Path> watchKeys = new HashMap<>();
    
    @EventListener
    @Async
    public void startWatching(ApplicationReadyEvent event) throws IOException {
        watchService = FileSystems.getDefault().newWatchService();
        
        Path bankStatementsDir = Paths.get(applicationProperties.getBankStatementsPath());
        Path invoicesDir = Paths.get(applicationProperties.getInvoicesPath());
        
        registerDirectory(bankStatementsDir, FileType.BANK_STATEMENT);
        registerDirectory(invoicesDir, FileType.INVOICE_REPORT);
        
        processEvents();
    }
    
    private void processEvents() {
        while (true) {
            WatchKey key = watchService.take();
            Path directory = watchKeys.get(key);
            
            for (WatchEvent<?> event : key.pollEvents()) {
                if (event.kind() == StandardWatchEventKinds.ENTRY_CREATE) {
                    Path file = directory.resolve((Path) event.context());
                    if (isExcelFile(file)) {
                        processFileAsync(file);
                    }
                }
            }
            key.reset();
        }
    }
}
```

### Webhook Integration
```java
@RestController
@RequestMapping("/api/webhooks")
public class WebhookController {
    
    @PostMapping("/bank-transaction")
    public ResponseEntity<?> receiveBankTransaction(@RequestBody BankTransactionWebhook webhook) {
        try {
            BankTransaction transaction = convertWebhookToTransaction(webhook);
            bankTransactionRepository.save(transaction);
            
            // Trigger immediate matching for single transaction
            matchingService.performSingleTransactionMatching(transaction);
            
            return ResponseEntity.ok(Map.of("status", "processed", "transactionId", transaction.getId()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
```

## Phase 6: Advanced Reporting Backend (1-2 weeks)

### Scheduled Report Generation
```java
@Service
public class ScheduledReportService {
    
    @Scheduled(cron = "0 0 8 * * MON") // Every Monday at 8 AM
    public void generateWeeklyReport() {
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(7);
        
        WeeklyMatchingReport report = reportGeneratorService.generateWeeklyReport(startDate, endDate);
        
        // Send via email or save to shared location
        emailService.sendWeeklyReport(report);
        fileService.saveReportToSharedLocation(report);
    }
    
    @Scheduled(cron = "0 0 9 1 * *") // First day of month at 9 AM
    public void generateMonthlyReport() {
        YearMonth lastMonth = YearMonth.now().minusMonths(1);
        MonthlyAnalyticsReport report = reportGeneratorService.generateMonthlyAnalytics(lastMonth);
        
        emailService.sendMonthlyReport(report);
    }
}
```

### Advanced Analytics Service
```java
@Service
public class AnalyticsService {
    
    public MatchingAccuracyReport calculateMatchingAccuracy(DateRange dateRange) {
        List<PaymentGroup> groups = paymentGroupRepository.findByCreatedAtBetween(
            dateRange.getStart(), dateRange.getEnd());
            
        return MatchingAccuracyReport.builder()
            .totalGroups(groups.size())
            .highConfidenceMatches(groups.stream().filter(g -> g.getConfidenceScore() > 0.8).count())
            .averageConfidenceScore(groups.stream().mapToDouble(PaymentGroup::getConfidenceScore).average().orElse(0.0))
            .classificationBreakdown(calculateClassificationBreakdown(groups))
            .storePerformance(calculateStorePerformance(groups))
            .build();
    }
    
    public List<ProcessingTimeMetric> getProcessingTimeMetrics() {
        // Analyze processing time trends
        return processingTimeRepository.findMetricsGroupedByDate();
    }
}
```

## Implementation Priority

| Phase | Backend Component | Priority | Estimated Effort |
|-------|------------------|----------|------------------|
| 1 | Enhanced Matching Logic | High | 2-3 weeks |
| 2 | Data Quality & Validation | High | 1-2 weeks |
| 3 | Performance & Scalability | Medium | 2-3 weeks |
| 4 | Advanced Business Logic | Medium | 2 weeks |
| 5 | Integration & External Services | Low | 2-3 weeks |
| 6 | Advanced Reporting Backend | Low | 1-2 weeks |

**Total Backend Enhancement Time**: 10-15 weeks

## Success Metrics

- **Matching Accuracy**: Improve from ~85% to >95%
- **Processing Speed**: Handle 10,000+ transactions in <5 minutes
- **Data Quality**: <0.5% duplicate/invalid records
- **API Performance**: All endpoints respond in <2 seconds
- **System Reliability**: 99.9% uptime with automated monitoring 