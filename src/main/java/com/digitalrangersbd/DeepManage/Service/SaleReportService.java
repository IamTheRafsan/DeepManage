package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.SaleReportItemDto;
import com.digitalrangersbd.DeepManage.Dto.SaleReportResponseDto;
import com.digitalrangersbd.DeepManage.Dto.SaleReportSaleDto;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import com.digitalrangersbd.DeepManage.Entity.SaleItem;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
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

    public SaleReportResponseDto getSaleReportByFilters(
            LocalDate startDate,
            LocalDate endDate,
            Long outletId,
            String customerId,
            String soldById,
            Long productId,
            Long paymentTypeId
    ) {
        checkPermission();

        List<Sale> sales = saleRepository.findSaleReportByFilters(
                startDate,
                endDate,
                outletId,
                customerId,
                soldById,
                productId,
                paymentTypeId
        );

        return buildReport(sales);
    }

    // ---- Main report builder
    private SaleReportResponseDto buildReport(List<Sale> sales) {

        SaleReportResponseDto report = new SaleReportResponseDto();

        List<SaleReportSaleDto> saleDtos = new ArrayList<>();

        double totalRevenue = 0.0;
        double totalQuantity = 0.0;

        for (Sale sale : sales) {
            SaleReportSaleDto saleDto = mapToSaleReportSaleDto(sale);

            saleDtos.add(saleDto);

            totalRevenue += saleDto.getTotalRevenue();
            totalQuantity += saleDto.getTotalQuantity();
        }

        report.setTotalSales((long) sales.size());
        report.setTotalRevenue(totalRevenue);
        report.setTotalQuantity(totalQuantity);
        report.setSales(saleDtos);

        return report;
    }

    // ---- Map Sale entity to clean Sale Report Sale DTO
    private SaleReportSaleDto mapToSaleReportSaleDto(Sale sale) {

        SaleReportSaleDto dto = new SaleReportSaleDto();

        dto.setId(sale.getId());
        dto.setReference(sale.getReference());
        dto.setSaleDate(sale.getSaleDate());

        if (sale.getCustomer() != null) {
            dto.setCustomerId(sale.getCustomer().getUser_id());
            dto.setCustomerName(getFullName(
                    sale.getCustomer().getFirstName(),
                    sale.getCustomer().getLastName()
            ));
        }

        if (sale.getSoldBy() != null) {
            dto.setSoldById(sale.getSoldBy().getUser_id());
            dto.setSoldByName(getFullName(
                    sale.getSoldBy().getFirstName(),
                    sale.getSoldBy().getLastName()
            ));
        }

        if (sale.getOutlet() != null) {
            dto.setOutletId(sale.getOutlet().getId());
            dto.setOutletName(sale.getOutlet().getName());
        }

        if (sale.getPaymentType() != null) {
            dto.setPaymentTypeId(sale.getPaymentType().getId());
            dto.setPaymentTypeName(sale.getPaymentType().getName());
        }

        List<SaleReportItemDto> itemDtos = new ArrayList<>();

        double saleTotalRevenue = 0.0;
        double saleTotalQuantity = 0.0;

        if (sale.getSaleItem() != null) {
            for (SaleItem item : sale.getSaleItem()) {
                SaleReportItemDto itemDto = mapToSaleReportItemDto(item);

                itemDtos.add(itemDto);

                saleTotalRevenue += itemDto.getTotal();
                saleTotalQuantity += itemDto.getQuantity();
            }
        }

        dto.setTotalRevenue(saleTotalRevenue);
        dto.setTotalQuantity(saleTotalQuantity);
        dto.setItems(itemDtos);

        return dto;
    }

    // ---- Map SaleItem entity to clean item DTO
    private SaleReportItemDto mapToSaleReportItemDto(SaleItem item) {

        SaleReportItemDto dto = new SaleReportItemDto();

        dto.setId(item.getId());

        double price = item.getPrice();
        double quantity = item.getQuantity();

        dto.setPrice(price);
        dto.setQuantity(quantity);
        dto.setTotal(price * quantity);

        if (item.getProduct() != null) {
            Product product = item.getProduct();

            dto.setProductId(product.getId());
            dto.setProductName(product.getName());
            dto.setProductCode(product.getCode());

            if (product.getBrand() != null) {
                dto.setBrandName(product.getBrand().getName());
            }

            if (product.getCategory() != null) {
                dto.setCategoryName(product.getCategory().getName());
            }
        }

        return dto;
    }

    // ---- Full name helper
    private String getFullName(String firstName, String lastName) {
        String first = firstName != null ? firstName : "";
        String last = lastName != null ? lastName : "";

        return (first + " " + last).trim();
    }

    // All sales
    public SaleReportResponseDto getAllSalesReport() {
        checkPermission();

        List<Sale> sales = saleRepository.findByDeletedFalse();

        return buildReport(sales);
    }

    // By date range
    public SaleReportResponseDto getSalesByDateRange(LocalDate startDate, LocalDate endDate) {
        checkPermission();

        List<Sale> sales =
                saleRepository.findByDeletedFalseAndSaleDateBetween(startDate, endDate);

        return buildReport(sales);
    }

    // By outlet
    public SaleReportResponseDto getSalesByOutlet(Long outletId) {
        checkPermission();

        List<Sale> sales =
                saleRepository.findByDeletedFalseAndOutletId(outletId);

        return buildReport(sales);
    }

    // By customer
    public SaleReportResponseDto getSalesByCustomer(String customerId) {
        checkPermission();

        List<Sale> sales =
                saleRepository.getActiveSalesByCustomer(customerId);

        return buildReport(sales);
    }

    // By soldBy / salesperson
    public SaleReportResponseDto getSalesBySoldBy(String soldById) {
        checkPermission();

        List<Sale> sales =
                saleRepository.getActiveSalesBySoldBy(soldById);

        return buildReport(sales);
    }

    // By product
    public SaleReportResponseDto getSalesByProduct(Long productId) {
        checkPermission();

        List<Sale> sales =
                saleRepository.findByDeletedFalseAndProductId(productId);

        return buildReport(sales);
    }

    // By payment type
    public SaleReportResponseDto getSalesByPaymentType(Long paymentTypeId) {
        checkPermission();

        List<Sale> sales =
                saleRepository.findByDeletedFalseAndPaymentTypeId(paymentTypeId);

        return buildReport(sales);
    }

    // Date range + outlet
    public SaleReportResponseDto getSalesByDateRangeAndOutlet(
            LocalDate startDate,
            LocalDate endDate,
            Long outletId) {

        checkPermission();

        List<Sale> sales =
                saleRepository.findByDeletedFalseAndSaleDateBetweenAndOutletId(
                        startDate, endDate, outletId
                );

        return buildReport(sales);
    }

    // Date range + customer
    public SaleReportResponseDto getSalesByDateRangeAndCustomer(
            LocalDate startDate,
            LocalDate endDate,
            String customerId) {

        checkPermission();

        List<Sale> sales =
                saleRepository.getActiveSalesByDateRangeAndCustomer(
                        startDate, endDate, customerId
                );

        return buildReport(sales);
    }

    // Date range + soldBy
    public SaleReportResponseDto getSalesByDateRangeAndSoldBy(
            LocalDate startDate,
            LocalDate endDate,
            String soldById) {

        checkPermission();

        List<Sale> sales =
                saleRepository.getActiveSalesByDateRangeAndSoldBy(
                        startDate, endDate, soldById
                );

        return buildReport(sales);
    }

    // Date range + payment type
    public SaleReportResponseDto getSalesByDateRangeAndPaymentType(
            LocalDate startDate,
            LocalDate endDate,
            Long paymentTypeId) {

        checkPermission();

        List<Sale> sales =
                saleRepository.findByDeletedFalseAndSaleDateBetweenAndPaymentTypeId(
                        startDate, endDate, paymentTypeId
                );

        return buildReport(sales);
    }
}