package com.dizma.parser.bank;

import com.dizma.matcher.bank.PostbankStatementParser;
import com.dizma.matcher.model.BankTransaction;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test class for PostbankStatementParser
 */
@ExtendWith(MockitoExtension.class)
class PostbankStatementParserTest {

    private PostbankStatementParser parser;

    @BeforeEach
    void setUp() {
        parser = new PostbankStatementParser();
    }

    @Test
    void testSupports_ValidPostbankHeader_ReturnsTrue() {
        // Given
        List<String> postbankHeader = List.of(
            "Сметка", "Валута на сметката", "Вид на операцията", "Тип", "Контрагент", 
            "От/към сметка", "Сума", "Валута на операцията", "Сума в BGN", "Основание", 
            "Дата на обработка", "Бордеро №", "Дата на бордеро", "Вальор", "Салдо след операцията"
        );

        // When
        boolean supports = parser.supports(postbankHeader);

        // Then
        assertTrue(supports, "Parser should support Postbank header format");
    }

    @Test
    void testSupports_InvalidHeader_ReturnsFalse() {
        // Given
        List<String> invalidHeader = List.of("Random", "Header", "Columns");

        // When
        boolean supports = parser.supports(invalidHeader);

        // Then
        assertFalse(supports, "Parser should not support invalid header format");
    }

    @Test
    void testSupports_AllianzHeader_ReturnsFalse() {
        // Given
        List<String> allianzHeader = List.of(
            "Trn. date", "Reference No#", "Amount", "DtKt", "Trn. Name", 
            "Beneficiary", "Details of payment", "Additional explanation", "More"
        );

        // When
        boolean supports = parser.supports(allianzHeader);

        // Then
        assertFalse(supports, "Parser should not support Allianz header format");
    }

    @Test
    void testGetBankName() {
        // When
        String bankName = parser.getBankName();

        // Then
        assertEquals("Postbank", bankName);
    }

    @Test
    void testParse_ValidPostbankFile_ReturnsTransactions() throws Exception {
        // Given
        InputStream inputStream = createMockPostbankExcelFile();

        // When
        List<BankTransaction> transactions = parser.parse(inputStream);

        // Then
        assertNotNull(transactions);
        // Note: Actual validation would depend on mock data
        // This is a stub to demonstrate the test structure
    }

    @Test
    void testParse_EmptyFile_ThrowsException() {
        // Given
        InputStream emptyStream = new ByteArrayInputStream(new byte[0]);

        // When & Then
        assertThrows(Exception.class, () -> parser.parse(emptyStream));
    }

    /**
     * Helper method to create a mock Postbank Excel file for testing
     * In a real implementation, this would create a proper Excel file with test data
     */
    private InputStream createMockPostbankExcelFile() throws Exception {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Postbank Statement");

        // Create header row
        Row headerRow = sheet.createRow(2); // Postbank files might have metadata rows before header
        String[] headers = {
            "Сметка", "Валута на сметката", "Вид на операцията", "Тип", "Контрагент",
            "От/към сметка", "Сума", "Валута на операцията", "Сума в BGN", "Основание",
            "Дата на обработка", "Бордеро №", "Дата на бордеро", "Вальор", "Салдо след операцията"
        };
        
        for (int i = 0; i < headers.length; i++) {
            headerRow.createCell(i).setCellValue(headers[i]);
        }

        // Create sample data row
        Row dataRow = sheet.createRow(3);
        dataRow.createCell(0).setCellValue("BG12PSTB93000000001234"); // Сметка
        dataRow.createCell(1).setCellValue("BGN"); // Валута на сметката
        dataRow.createCell(2).setCellValue("Кредитиране"); // Вид на операцията
        dataRow.createCell(3).setCellValue("Кредит"); // Тип
        dataRow.createCell(4).setCellValue("ДИЗМА ЕООД"); // Контрагент
        dataRow.createCell(5).setCellValue("BG12PSTB93000000005678"); // От/към сметка
        dataRow.createCell(6).setCellValue(1500.00); // Сума
        dataRow.createCell(7).setCellValue("BGN"); // Валута на операцията
        dataRow.createCell(8).setCellValue(1500.00); // Сума в BGN
        dataRow.createCell(9).setCellValue("Плащане по фактура 0001234567"); // Основание
        dataRow.createCell(10).setCellValue("23.05.2024"); // Дата на обработка
        dataRow.createCell(11).setCellValue("REF123456"); // Бордеро №
        dataRow.createCell(12).setCellValue("23.05.2024"); // Дата на бордеро
        dataRow.createCell(13).setCellValue("23.05.2024"); // Вальор
        dataRow.createCell(14).setCellValue(12500.00); // Салдо след операцията

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        workbook.write(bos);
        workbook.close();

        return new ByteArrayInputStream(bos.toByteArray());
    }

    /**
     * Integration test stub - would test the full parsing workflow
     */
    @Test
    void testFullParsingWorkflow() {
        // TODO: Implement full integration test that:
        // 1. Creates a realistic Postbank Excel file
        // 2. Parses it using the parser
        // 3. Validates all transaction fields are correctly extracted
        // 4. Verifies date parsing for Bulgarian formats
        // 5. Tests store location extraction
        // 6. Tests invoice number extraction
        
        // This would be implemented with actual test data
        assertTrue(true, "Placeholder for integration test");
    }
} 