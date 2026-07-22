package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Entity.Sale;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CsvExportService {

    public String generateSalesCsv(List<Sale> sales) {
        StringBuilder csvBuilder = new StringBuilder();
        csvBuilder.append("ID,Reference,Sale Date,Customer,Outlet,Payment Type,Total Amount,Paid Amount,Payment Status\n");

        for (Sale sale : sales) {
            String customerName = sale.getCustomer() != null ? sale.getCustomer().getFirstName() : "N/A";
            String outletName = sale.getOutlet() != null ? sale.getOutlet().getName() : "N/A";
            String paymentTypeName = sale.getPaymentType() != null ? sale.getPaymentType().getName() : "N/A";

            csvBuilder.append(sale.getId()).append(",")
                    .append(escapeSpecialCharacters(sale.getReference())).append(",")
                    .append(sale.getSaleDate()).append(",")
                    .append(escapeSpecialCharacters(customerName)).append(",")
                    .append(escapeSpecialCharacters(outletName)).append(",")
                    .append(escapeSpecialCharacters(paymentTypeName)).append(",")
                    .append(sale.getTotalAmount()).append(",")
                    .append(sale.getPaidAmount()).append(",")
                    .append(sale.getPaymentStatus()).append("\n");
        }
        return csvBuilder.toString();
    }

    private String escapeSpecialCharacters(String data) {
        if (data == null) return "";
        String escapedData = data.replaceAll("\\R", " ");
        if (data.contains(",") || data.contains("\"") || data.contains("'")) {
            data = data.replace("\"", "\"\"");
            escapedData = "\"" + data + "\"";
        }
        return escapedData;
    }
}
