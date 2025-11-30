package com.dizma.matcher.bank;

import com.dizma.matcher.model.BankTransaction;

import java.io.InputStream;
import java.util.List;

/**
 * Interface for parsing bank statement files from different banks.
 * Each bank format should implement this interface to provide unified parsing capabilities.
 */
public interface BankStatementParser {
    
    /**
     * Determines if this parser supports the given header row format.
     * 
     * @param headerRow The header row cells as strings
     * @return true if this parser can handle the format, false otherwise
     */
    boolean supports(List<String> headerRow);
    
    /**
     * Parses the bank statement Excel file and returns a list of bank transactions.
     * 
     * @param excelInputStream Input stream of the Excel file
     * @return List of parsed BankTransaction objects
     * @throws Exception if parsing fails
     */
    List<BankTransaction> parse(InputStream excelInputStream) throws Exception;
    
    /**
     * Returns the name of the bank/format this parser handles.
     * Used for logging and identification purposes.
     * 
     * @return The bank name (e.g., "Allianz", "Postbank", "DSK")
     */
    String getBankName();
} 