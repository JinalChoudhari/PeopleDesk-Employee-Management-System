package com.peopledesk.report;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportExportServiceTest {

    private final ReportExportService exporter = new ReportExportService();
    private final ReportData data = new ReportData("Test report", List.of("Name", "Status"),
            List.of(List.of("Asha", "Active"), List.of("Ravi", "Inactive")));

    @Test
    void excelContainsHeaderAndRows() throws Exception {
        byte[] bytes = exporter.toExcel(data);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals("Name", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Ravi", sheet.getRow(2).getCell(0).getStringCellValue());
            assertEquals(3, sheet.getPhysicalNumberOfRows());
        }
    }

    @Test
    void pdfIsAValidPdfFile() {
        byte[] bytes = exporter.toPdf(data);
        assertTrue(bytes.length > 200);
        assertEquals("%PDF", new String(bytes, 0, 4, StandardCharsets.US_ASCII));
    }
}
