package com.peopledesk.report;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.peopledesk.common.BusinessException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/** Excel export (Apache POI) and PDF export (OpenPDF). */
@Service
public class ReportExportService {

    public byte[] toExcel(ReportData report) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(WorkbookUtil.createSafeSheetName(report.getTitle()));

            org.apache.poi.ss.usermodel.Font boldFont = wb.createFont();
            boldFont.setBold(true);
            CellStyle header = wb.createCellStyle();
            header.setFont(boldFont);
            header.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row head = sheet.createRow(0);
            for (int c = 0; c < report.getHeaders().size(); c++) {
                Cell cell = head.createCell(c);
                cell.setCellValue(report.getHeaders().get(c));
                cell.setCellStyle(header);
            }
            int r = 1;
            for (List<String> line : report.getRows()) {
                Row row = sheet.createRow(r++);
                for (int c = 0; c < line.size(); c++) row.createCell(c).setCellValue(line.get(c));
            }
            for (int c = 0; c < report.getHeaders().size(); c++) sheet.autoSizeColumn(c);
            sheet.createFreezePane(0, 1);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new BusinessException("The Excel file could not be created. Please try again.");
        }
    }

    public byte[] toPdf(ReportData report) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            int columns = report.getHeaders().size();
            Document doc = new Document(columns > 6 ? PageSize.A4.rotate() : PageSize.A4, 30, 30, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph(report.getTitle(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14)));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(columns);
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8);
            for (String h : report.getHeaders()) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headFont));
                cell.setBackgroundColor(new Color(226, 232, 240));
                cell.setPadding(4);
                table.addCell(cell);
            }
            for (List<String> line : report.getRows()) {
                for (String value : line) {
                    PdfPCell cell = new PdfPCell(new Phrase(value == null ? "" : value, cellFont));
                    cell.setPadding(3);
                    cell.setHorizontalAlignment(Element.ALIGN_LEFT);
                    table.addCell(cell);
                }
            }
            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            throw new BusinessException("The PDF could not be created. Please try again.");
        }
    }
}
