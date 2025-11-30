package com.dizma.matcher.bank;

import com.dizma.matcher.model.BankTransaction;
import com.dizma.matcher.util.ExcelCellParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Delegator that automatically detects the bank format and delegates parsing to the appropriate parser.
 * Supports Allianz, Postbank, and DSK formats.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BankStatementParserDelegator {

    private final List<BankStatementParser> parsers;

    /**
     * Parses the bank statement by auto-detecting the format and delegating to the appropriate parser.
     * 
     * @param stream Input stream of the Excel file
     * @return List of parsed BankTransaction objects
     * @throws Exception if no suitable parser is found or parsing fails
     */
    public List<BankTransaction> parse(InputStream stream) throws Exception {
        // Convert stream to byte array so we can read it multiple times
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int length;
        while ((length = stream.read(buffer)) != -1) {
            baos.write(buffer, 0, length);
        }
        byte[] data = baos.toByteArray();
        
        // Detect header to determine format
        List<String> headerRow = detectHeader(new ByteArrayInputStream(data));
        
        log.info("Detected header row with {} columns: {}", headerRow.size(), 
                 headerRow.size() > 5 ? headerRow.subList(0, 5) + "..." : headerRow);
        
        // Find compatible parser
        BankStatementParser selectedParser = parsers.stream()
                .filter(parser -> parser.supports(headerRow))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                    "Unsupported bank statement format. Header: " + String.join(", ", headerRow)));
        
        log.info("Selected {} parser for processing", selectedParser.getBankName());
        
        // Use the selected parser to parse the file
        List<BankTransaction> transactions = selectedParser.parse(new ByteArrayInputStream(data));
        
        log.info("Successfully parsed {} transactions using {} parser", 
                 transactions.size(), selectedParser.getBankName());
        
        return transactions;
    }

    /**
     * Detects the header row by scanning the first 15 rows and finding the row with the most relevant keywords.
     * 
     * @param stream Input stream of the Excel file
     * @return List of header column values
     * @throws Exception if header detection fails
     */
    private List<String> detectHeader(InputStream stream) throws Exception {
        try (Workbook workbook = new XSSFWorkbook(stream)) {
            Sheet sheet = workbook.getSheetAt(0);
            
            List<String> bestHeaderRow = new ArrayList<>();
            int bestScore = 0;
            int bestRowIndex = -1;
            
            // Scan first 15 rows for potential headers
            for (int i = 0; i <= Math.min(15, sheet.getLastRowNum()); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                List<String> rowCells = new ArrayList<>();
                int nonEmptyCount = 0;
                
                // Read up to 15 columns
                for (int j = 0; j < 15; j++) {
                    Cell cell = row.getCell(j);
                    String cellValue = "";
                    if (cell != null) {
                        cellValue = ExcelCellParser.getCellStringValue(cell);
                        if (!cellValue.trim().isEmpty()) {
                            nonEmptyCount++;
                        }
                    }
                    rowCells.add(cellValue);
                }
                
                // Score this row based on keywords and structure
                int score = scoreRowAsHeader(rowCells, nonEmptyCount);
                
                if (score > bestScore && nonEmptyCount >= 3) {
                    bestScore = score;
                    bestHeaderRow = new ArrayList<>(rowCells);
                    bestRowIndex = i;
                }
            }
            
            if (bestRowIndex == -1) {
                throw new IllegalArgumentException("Could not detect header row in bank statement file");
            }
            
            log.info("Detected header at row {} with score {}", bestRowIndex + 1, bestScore);
            return bestHeaderRow;
        }
    }

    /**
     * Scores a row based on how likely it is to be a header row.
     * 
     * @param rowCells The cells in the row
     * @param nonEmptyCount Number of non-empty cells
     * @return Score (higher = more likely to be header)
     */
    private int scoreRowAsHeader(List<String> rowCells, int nonEmptyCount) {
        int score = 0;
        
        // Base score for having multiple non-empty cells
        score += nonEmptyCount * 2;
        
        // Known header keywords for all supported banks
        List<String> allKeywords = List.of(
            // Allianz
            "Trn. date", "Reference", "Amount", "DtKt", "Beneficiary", "Details",
            // Postbank
            "Сметка", "Валута на сметката", "Вид на операцията", "Контрагент", "Основание", "Дата на обработка",
            // DSK
            "Дата", "Основание", "Наредител/Получател", "Вид на трансакцията", "Дебит BGN", "Кредит BGN"
        );
        
        // Score based on keyword matches
        for (String cell : rowCells) {
            if (cell != null) {
                for (String keyword : allKeywords) {
                    if (cell.contains(keyword)) {
                        score += 10; // High score for exact keyword match
                        break;
                    }
                }
                
                // Additional scoring for Bulgarian banking terms
                String cellUpper = cell.toUpperCase();
                if (cellUpper.contains("ДАТА") || cellUpper.contains("DATE")) score += 5;
                if (cellUpper.contains("СУМА") || cellUpper.contains("AMOUNT")) score += 5;
                if (cellUpper.contains("РЕФЕРЕНЦИЯ") || cellUpper.contains("REFERENCE")) score += 5;
                if (cellUpper.contains("ОПИСАНИЕ") || cellUpper.contains("DESCRIPTION")) score += 5;
                if (cellUpper.contains("BGN") || cellUpper.contains("БГН")) score += 3;
            }
        }
        
        return score;
    }
} 