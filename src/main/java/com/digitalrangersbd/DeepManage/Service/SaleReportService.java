package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.SaleReportDto;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import com.digitalrangersbd.DeepManage.Entity.SaleItem;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class SaleReportService {

    private final SaleRepository saleRepository;
    private final RoleAuthorization roleAuthorization;

    public SaleReportService(SaleRepository saleRepository, RoleAuthorization roleAuthorization) {
        this.saleRepository = saleRepository;
        this.roleAuthorization = roleAuthorization;
    }

    // ---- Permission check 
    private void checkPermission() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewSaleReportPermission(userId)) {
            throw new SecurityException("User does not have permission to view sale reports.");
        }
    }


    private SaleReportDto buildReport(List<Sale> sales) {
        SaleReportDto report = new SaleReportDto();
        report.setTotalSales(sales.size());
        report.setSales(sales);

        double totalRevenue = 0;
        double totalQuantity = 0;

        for (Sale sale : sales) {
            if (sale.getSaleItem() != null) {
                for (SaleItem item : sale.getSaleItem()) {
                    totalRevenue += item.getPrice() * item.getQuantity();
                    totalQuantity += item.getQuantity();
                }
            }
        }

        report.setTotalRevenue(totalRevenue);
        report.setTotalQuantity(totalQuantity);
        return report;
    }

    //  All sales 
    public SaleReportDto getAllSalesReport() {
        checkPermission();
        List<Sale> sales = saleRepository.findByDeletedFalse();
        return buildReport(sales);
    }

    //  By date range 
    public SaleReportDto getSalesByDateRange(LocalDate startDate, LocalDate endDate) {
        checkPermission();
        List<Sale> sales = saleRepository.findByDeletedFalseAndSaleDateBetween(startDate, endDate);
        return buildReport(sales);
    }

    //  By outlet 
    public SaleReportDto getSalesByOutlet(Long outletId) {
        checkPermission();
        List<Sale> sales = saleRepository.findByDeletedFalseAndOutletId(outletId);
        return buildReport(sales);
    }

    //  By customer 
    public SaleReportDto getSalesByCustomer(String customerId) {
        checkPermission();
        List<Sale> sales = saleRepository.getActiveSalesByCustomer(customerId);
        return buildReport(sales);
    }

    //  By soldBy (salesperson) 
    public SaleReportDto getSalesBySoldBy(String soldById) {
        checkPermission();
        List<Sale> sales = saleRepository.getActiveSalesBySoldBy(soldById);
        return buildReport(sales);
    }

    //  By product 
    public SaleReportDto getSalesByProduct(Long productId) {
        checkPermission();
        List<Sale> sales = saleRepository.findByDeletedFalseAndProductId(productId);
        return buildReport(sales);
    }

    //  By payment type 
    public SaleReportDto getSalesByPaymentType(Long paymentTypeId) {
        checkPermission();
        List<Sale> sales = saleRepository.findByDeletedFalseAndPaymentTypeId(paymentTypeId);
        return buildReport(sales);
    }

    //  Date range + outlet 
    public SaleReportDto getSalesByDateRangeAndOutlet(LocalDate startDate, LocalDate endDate, Long outletId) {
        checkPermission();
        List<Sale> sales = saleRepository.findByDeletedFalseAndSaleDateBetweenAndOutletId(startDate, endDate, outletId);
        return buildReport(sales);
    }

    //  Date range + customer 
    public SaleReportDto getSalesByDateRangeAndCustomer(LocalDate startDate, LocalDate endDate, String customerId) {
        checkPermission();
        List<Sale> sales = saleRepository.getActiveSalesByDateRangeAndCustomer(startDate, endDate, customerId);
        return buildReport(sales);
    }

    //  Date range + soldBy 
    public SaleReportDto getSalesByDateRangeAndSoldBy(LocalDate startDate, LocalDate endDate, String soldById) {
        checkPermission();
        List<Sale> sales = saleRepository.getActiveSalesByDateRangeAndSoldBy(startDate, endDate, soldById);
        return buildReport(sales);
    }

    //  Date range + payment type 
    public SaleReportDto getSalesByDateRangeAndPaymentType(LocalDate startDate, LocalDate endDate, Long paymentTypeId) {
        checkPermission();
        List<Sale> sales = saleRepository.findByDeletedFalseAndSaleDateBetweenAndPaymentTypeId(startDate, endDate, paymentTypeId);
        return buildReport(sales);
    }

}
