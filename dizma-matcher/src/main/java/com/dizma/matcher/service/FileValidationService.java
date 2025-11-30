package com.dizma.matcher.service;

import com.dizma.matcher.exception.DuplicateFileException;
import com.dizma.matcher.exception.InvalidFileException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
@RequiredArgsConstructor
public class FileValidationService {
    
    // In-memory storage for file checksums (in production, use database)
    private final Set<String> processedFileChecksums = ConcurrentHashMap.newKeySet();
    
    /**
     * Validates an uploaded file
     * @param file The file to validate
     * @param expectedType The expected file type (bank, invoice, metadata)
     * @throws InvalidFileException if the file is invalid
     * @throws DuplicateFileException if the file has already been processed
     */
    public void validateFile(MultipartFile file, String expectedType) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("File cannot be empty");
        }
        
        // Check file extension
        String filename = file.getOriginalFilename();
        if (filename == null || (!filename.toLowerCase().endsWith(".xlsx") && !filename.toLowerCase().endsWith(".xls"))) {
            throw new InvalidFileException("File must be in Excel format (.xlsx or .xls)");
        }
        
        // Check file size (max 10MB)
        if (file.getSize() > 10 * 1024 * 1024) {
            throw new InvalidFileException("File size exceeds maximum allowed size of 10MB");
        }
        
        // Calculate checksum and check for duplicates
        String checksum = calculateChecksum(file);
        if (isDuplicate(checksum)) {
            throw new DuplicateFileException("This file has already been processed. Checksum: " + checksum);
        }
        
        // Validate file structure based on type
        validateFileStructure(file, expectedType);
        
        // Mark file as processed
        markAsProcessed(checksum);
    }
    
    /**
     * Validates the structure of the Excel file based on expected type
     */
    private void validateFileStructure(MultipartFile file, String expectedType) {
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                throw new InvalidFileException("Excel file must contain at least one sheet");
            }
            
            switch (expectedType.toLowerCase()) {
                case "bank":
                    validateBankStatementStructure(sheet);
                    break;
                case "invoice":
                    validateInvoiceStructure(sheet);
                    break;
                case "metadata":
                    validateMetadataStructure(sheet);
                    break;
                default:
                    throw new InvalidFileException("Unknown file type: " + expectedType);
            }
        } catch (IOException e) {
            throw new InvalidFileException("Failed to read Excel file: " + e.getMessage(), e);
        }
    }
    
    /**
     * Validates bank statement file structure
     */
    private void validateBankStatementStructure(Sheet sheet) {
        // Check for minimum required rows
        if (sheet.getLastRowNum() < 8) {
            throw new InvalidFileException("Bank statement file appears to be empty or invalid");
        }
        
        // Look for header row indicators
        boolean foundHeader = false;
        for (int i = 0; i <= Math.min(20, sheet.getLastRowNum()); i++) {
            if (sheet.getRow(i) != null && sheet.getRow(i).getCell(0) != null) {
                String cellValue = sheet.getRow(i).getCell(0).toString();
                if (cellValue.contains("Trn. date") || cellValue.contains("Transaction")) {
                    foundHeader = true;
                    break;
                }
            }
        }
        
        if (!foundHeader) {
            throw new InvalidFileException("Bank statement file does not contain expected header row");
        }
    }
    
    /**
     * Validates invoice file structure
     */
    private void validateInvoiceStructure(Sheet sheet) {
        // Check for minimum required rows
        if (sheet.getLastRowNum() < 5) {
            throw new InvalidFileException("Invoice file appears to be empty or invalid");
        }
        
        // Look for header row indicators
        boolean foundHeader = false;
        for (int i = 0; i <= Math.min(20, sheet.getLastRowNum()); i++) {
            if (sheet.getRow(i) != null && sheet.getRow(i).getCell(0) != null) {
                String cellValue = sheet.getRow(i).getCell(0).toString();
                if (cellValue.equals("РМ") || cellValue.contains("Invoice")) {
                    foundHeader = true;
                    break;
                }
            }
        }
        
        if (!foundHeader) {
            throw new InvalidFileException("Invoice file does not contain expected header row");
        }
    }
    
    /**
     * Validates metadata file structure
     */
    private void validateMetadataStructure(Sheet sheet) {
        // Check for minimum required rows
        if (sheet.getLastRowNum() < 1) {
            throw new InvalidFileException("Metadata file appears to be empty");
        }
        
        // Metadata files are more flexible, just ensure there's data
        boolean hasData = false;
        for (int i = 0; i <= Math.min(10, sheet.getLastRowNum()); i++) {
            if (sheet.getRow(i) != null && sheet.getRow(i).getPhysicalNumberOfCells() > 0) {
                hasData = true;
                break;
            }
        }
        
        if (!hasData) {
            throw new InvalidFileException("Metadata file does not contain any data");
        }
    }
    
    /**
     * Calculates SHA-256 checksum of the file
     */
    private String calculateChecksum(MultipartFile file) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] fileBytes = file.getBytes();
            byte[] hashBytes = digest.digest(fileBytes);
            
            // Convert to hex string
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            
            return hexString.toString();
        } catch (IOException | NoSuchAlgorithmException e) {
            log.error("Failed to calculate file checksum", e);
            // Don't block upload if checksum fails, just return filename + size as fallback
            return file.getOriginalFilename() + "_" + file.getSize();
        }
    }
    
    /**
     * Checks if a file with this checksum has already been processed
     */
    private boolean isDuplicate(String checksum) {
        return processedFileChecksums.contains(checksum);
    }
    
    /**
     * Marks a file as processed
     */
    private void markAsProcessed(String checksum) {
        processedFileChecksums.add(checksum);
    }
    
    /**
     * Clears the processed files cache (for testing or admin purposes)
     */
    public void clearProcessedFilesCache() {
        processedFileChecksums.clear();
        log.info("Cleared processed files cache");
    }
} 