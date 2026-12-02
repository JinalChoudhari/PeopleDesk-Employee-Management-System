package com.peopledesk.payroll;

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
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.text.DecimalFormat;

/** Builds the downloadable payslip PDF with OpenPDF. */
@Service
public class PayslipPdfService {

    public byte[] build(Payroll p, String companyName) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 48, 48, 48, 48);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 11);

            doc.add(new Paragraph(companyName, title));
            doc.add(new Paragraph("Payslip for " + p.getMonthLabel(), bold));
            doc.add(new Paragraph(" "));

            PdfPTable info = new PdfPTable(2);
            info.setWidthPercentage(100);
            row(info, "Employee", p.getEmployee().getFullName(), bold, normal);
            row(info, "Employee ID", p.getEmployee().getEmployeeCode(), bold, normal);
            row(info, "Department", p.getEmployee().getDepartment().getName(), bold, normal);
            row(info, "Designation", p.getEmployee().getDesignation() == null ? "-" : p.getEmployee().getDesignation(), bold, normal);
            doc.add(info);
            doc.add(new Paragraph(" "));

            DecimalFormat money = new DecimalFormat("#,##0.00");
            PdfPTable pay = new PdfPTable(2);
            pay.setWidthPercentage(100);
            row(pay, "Gross salary", "Rs. " + money.format(p.getGrossSalary()), bold, normal);
            row(pay, "Total deductions", "Rs. " + money.format(p.getDeductions()), bold, normal);
            row(pay, "Net pay", "Rs. " + money.format(p.getNetPay()), bold, bold);
            doc.add(pay);

            if (p.getDeductionNotes() != null) {
                doc.add(new Paragraph(" "));
                doc.add(new Paragraph("Deduction notes: " + p.getDeductionNotes(), normal));
            }
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("This is a system-generated payslip.", FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9)));
            doc.close();
            return out.toByteArray();
        } catch (DocumentException | java.io.IOException e) {
            throw new BusinessException("The payslip PDF could not be created. Please try again.");
        }
    }

    private void row(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell a = new PdfPCell(new Phrase(label, labelFont));
        PdfPCell b = new PdfPCell(new Phrase(value, valueFont));
        a.setPadding(6);
        b.setPadding(6);
        b.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(a);
        table.addCell(b);
    }
}
