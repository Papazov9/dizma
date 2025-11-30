package com.dizma.matcher.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.hibernate6.Hibernate6Module;
import org.modelmapper.ModelMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Application configuration for shared beans and utilities.
 */
@Configuration
public class AppConfig {
    
    /**
     * ModelMapper bean for object mapping between entities and DTOs.
     *
     * @return configured ModelMapper instance
     */
    @Bean
    public ModelMapper modelMapper() {
        ModelMapper modelMapper = new ModelMapper();
        // Configure any custom mappings here if needed
        return modelMapper;
    }
    
    /**
     * ObjectMapper configuration to handle Hibernate lazy loading and Java 8 time types.
     * This prevents Jackson serialization errors with Hibernate entities and dates.
     *
     * @return configured ObjectMapper instance
     */
    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        
        // Register JSR310 module for Java 8 time support
        mapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        
        // Register Hibernate module to handle lazy loading
        Hibernate6Module hibernateModule = new Hibernate6Module();
        hibernateModule.configure(Hibernate6Module.Feature.FORCE_LAZY_LOADING, false);
        hibernateModule.configure(Hibernate6Module.Feature.SERIALIZE_IDENTIFIER_FOR_LAZY_NOT_LOADED_OBJECTS, true);
        mapper.registerModule(hibernateModule);
        
        // Disable timestamps for dates (use ISO format)
        mapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        
        return mapper;
    }
    
    /**
     * Helper bean for Apache POI operations.
     * This demonstrates how to create utility beans for Excel processing.
     *
     * @return PoiHelper instance
     */
    @Bean
    public PoiHelper poiHelper() {
        return new PoiHelper();
    }
    
    /**
     * Inner utility class for Apache POI operations.
     * Example of encapsulating shared Excel processing logic.
     */
    public static class PoiHelper {
        
        /**
         * Detects the correct workbook type (XLSX, XLS) based on the file name.
         *
         * @param fileName the Excel file name
         * @return true if it's an XLSX file, false for XLS
         */
        public boolean isXlsxFile(String fileName) {
            if (fileName == null) {
                return true; // Default to XLSX
            }
            return fileName.toLowerCase().endsWith(".xlsx");
        }
        
        /**
         * Helper method to create date format patterns based on locale.
         *
         * @param isRussianFormat whether to use Russian date format
         * @return appropriate date format pattern
         */
        public String getDatePattern(boolean isRussianFormat) {
            return isRussianFormat ? "dd.MM.yyyy" : "yyyy-MM-dd";
        }
    }
} 