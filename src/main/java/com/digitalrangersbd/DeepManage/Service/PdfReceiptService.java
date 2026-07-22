package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Entity.Sale;
import com.digitalrangersbd.DeepManage.Entity.SaleItem;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;

@Service
public class PdfReceiptService {

    public byte[] generateSaleReceiptPdf(Sale sale) {
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, outputStream);
            document.open();

            Font titleFont = new Font(Font.HELVETICA, 18, Font.BOLD);
            Font normalFont = new Font(Font.HELVETICA, 12, Font.NORMAL);

            document.add(new Paragraph("Invoice / Receipt", titleFont));
            document.add(new Paragraph("Reference: " + sale.getReference(), normalFont));
            document.add(new Paragraph("Date: " + sale.getSaleDate(), normalFont));
            if (sale.getCustomer() != null) {
                document.add(new Paragraph("Customer: " + sale.getCustomer().getFirstName() + " " + sale.getCustomer().getLastName(), normalFont));
            }
            document.add(new Paragraph("\n"));

            PdfPTable table = new PdfPTable(4);
            table.setWidthPercentage(100);
            table.addCell("Product");
            table.addCell("Quantity");
            table.addCell("Price");
            table.addCell("Total");

            for (SaleItem item : sale.getSaleItem()) {
                table.addCell(item.getProduct().getName());
                table.addCell(String.valueOf(item.getQuantity()));
                table.addCell(String.valueOf(item.getPrice()));
                table.addCell(String.valueOf(item.getItemTotal()));
            }

            document.add(table);
            document.add(new Paragraph("\n"));
            document.add(new Paragraph("Total Amount: $" + sale.getTotalAmount(), titleFont));
            document.add(new Paragraph("Paid Amount: $" + sale.getPaidAmount(), normalFont));
            document.add(new Paragraph("Status: " + sale.getPaymentStatus(), normalFont));

            document.close();
            return outputStream.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error generating PDF receipt", e);
        }
    }
}
