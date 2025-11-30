package com.dizma.matcher.util;

import com.dizma.matcher.dto.ComprehensiveMatchDto.ScenarioInfo;
import com.dizma.matcher.model.PaymentClassification;

import java.util.HashMap;
import java.util.Map;

/**
 * Maps scenario codes to their business meanings and classifications.
 * Based on the payment combinations provided:
 * - D1-D6: Direct sales (100% payment)
 * - C1-C10: Complex scenarios (prepayment + final payment)
 */
public class ScenarioCodeMapper {
    
    private static final Map<String, ScenarioInfo> SCENARIO_MAP = new HashMap<>();
    
    static {
        // Direct sale scenarios (100% payment)
        SCENARIO_MAP.put("D1", ScenarioInfo.builder()
                .code("D1")
                .description("100% в брой - директна продажба/предплатена поръчка")
                .category("DIRECT_SALE")
                .badgeColor("#28a745") // Green
                .build());
                
        SCENARIO_MAP.put("D2", ScenarioInfo.builder()
                .code("D2")
                .description("100% с карта - директна продажба/предплатена поръчка")
                .category("DIRECT_SALE")
                .badgeColor("#28a745")
                .build());
                
        SCENARIO_MAP.put("D3", ScenarioInfo.builder()
                .code("D3")
                .description("100% банков превод - директна продажба/предплатена поръчка")
                .category("DIRECT_SALE")
                .badgeColor("#28a745")
                .build());
                
        SCENARIO_MAP.put("D4", ScenarioInfo.builder()
                .code("D4")
                .description("100% чрез лизинг - директна продажба/предплатена поръчка")
                .category("DIRECT_SALE")
                .badgeColor("#28a745")
                .build());
                
        SCENARIO_MAP.put("D5", ScenarioInfo.builder()
                .code("D5")
                .description("30% брой + 70% лизинг - директна продажба/предплатена поръчка")
                .category("DIRECT_SALE")
                .badgeColor("#28a745")
                .build());
                
        SCENARIO_MAP.put("D6", ScenarioInfo.builder()
                .code("D6")
                .description("30% карта1 + 70% карта2 - директна продажба/предплатена поръчка")
                .category("DIRECT_SALE")
                .badgeColor("#28a745")
                .build());
        
        // Complex transaction scenarios (капаро + доплащане)
        SCENARIO_MAP.put("C1", ScenarioInfo.builder()
                .code("C1")
                .description("Капаро в брой + Доплащане в брой")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#ffc107") // Yellow
                .build());
                
        SCENARIO_MAP.put("C2", ScenarioInfo.builder()
                .code("C2")
                .description("Капаро с карта + Доплащане в брой")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#ffc107")
                .build());
                
        SCENARIO_MAP.put("C3", ScenarioInfo.builder()
                .code("C3")
                .description("Капаро банков превод + Доплащане в брой")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#ffc107")
                .build());
                
        SCENARIO_MAP.put("C4", ScenarioInfo.builder()
                .code("C4")
                .description("Капаро в брой + Доплащане с карта")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#ffc107")
                .build());
                
        SCENARIO_MAP.put("C5", ScenarioInfo.builder()
                .code("C5")
                .description("Капаро с карта + Доплащане с карта")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#ffc107")
                .build());
                
        SCENARIO_MAP.put("C6", ScenarioInfo.builder()
                .code("C6")
                .description("Капаро в брой + Доплащане банков превод")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#ffc107")
                .build());
                
        SCENARIO_MAP.put("C7", ScenarioInfo.builder()
                .code("C7")
                .description("Капаро банков превод + Доплащане банков превод")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#ffc107")
                .build());
                
        SCENARIO_MAP.put("C8", ScenarioInfo.builder()
                .code("C8")
                .description("Няма капаро + Доплащане в брой")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#17a2b8") // Blue
                .build());
                
        SCENARIO_MAP.put("C9", ScenarioInfo.builder()
                .code("C9")
                .description("Няма капаро + Доплащане банков превод")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#17a2b8")
                .build());
                
        SCENARIO_MAP.put("C10", ScenarioInfo.builder()
                .code("C10")
                .description("Капаро с карта + Доплащане банков превод")
                .category("COMPLEX_TRANSACTION")
                .badgeColor("#ffc107")
                .build());
    }
    
    /**
     * Get scenario information by code
     */
    public static ScenarioInfo getScenarioInfo(String code) {
        if (code == null) {
            return ScenarioInfo.builder()
                    .code("UNKNOWN")
                    .description("Неизвестен сценарий")
                    .category("UNKNOWN")
                    .badgeColor("#6c757d") // Gray
                    .build();
        }
        return SCENARIO_MAP.getOrDefault(code.toUpperCase(), 
                ScenarioInfo.builder()
                        .code(code)
                        .description("Неизвестен сценарий: " + code)
                        .category("UNKNOWN")
                        .badgeColor("#6c757d")
                        .build());
    }
    
    /**
     * Determine payment classification based on scenario code
     */
    public static PaymentClassification getClassificationForScenario(String scenarioCode) {
        if (scenarioCode == null) {
            return PaymentClassification.UNMATCHED;
        }
        
        String code = scenarioCode.toUpperCase();
        
        // D codes are direct sales
        if (code.startsWith("D")) {
            return PaymentClassification.DIRECT_SALE;
        }
        
        // C codes can be prepayments or final payments
        // This needs additional context from the actual payment data
        if (code.startsWith("C")) {
            // C8 and C9 specifically mention "no prepayment"
            if ("C8".equals(code) || "C9".equals(code)) {
                return PaymentClassification.FINAL_PAYMENT;
            }
            // Other C codes imply a two-payment scenario
            // The classification depends on whether this is the first or second payment
            // This should be determined by the business logic
            return PaymentClassification.PREPAYMENT; // Default for C codes
        }
        
        return PaymentClassification.UNMATCHED;
    }
    
    /**
     * Check if scenario code represents a complex (multi-payment) scenario
     */
    public static boolean isComplexScenario(String scenarioCode) {
        return scenarioCode != null && scenarioCode.toUpperCase().startsWith("C");
    }
    
    /**
     * Check if scenario code represents a direct sale
     */
    public static boolean isDirectSale(String scenarioCode) {
        return scenarioCode != null && scenarioCode.toUpperCase().startsWith("D");
    }
} 