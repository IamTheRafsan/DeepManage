package com.digitalrangersbd.DeepManage.Dto;

import java.util.List;

public class SaleReportResponseDto {

    private Long totalSales;
    private double totalRevenue;
    private double totalQuantity;
    private List<SaleReportSaleDto> sales;

    public Long getTotalSales() {
        return totalSales;
    }

    public void setTotalSales(Long totalSales) {
        this.totalSales = totalSales;
    }

    public double getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(double totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public double getTotalQuantity() {
        return totalQuantity;
    }

    public void setTotalQuantity(double totalQuantity) {
        this.totalQuantity = totalQuantity;
    }

    public List<SaleReportSaleDto> getSales() {
        return sales;
    }

    public void setSales(List<SaleReportSaleDto> sales) {
        this.sales = sales;
    }
}