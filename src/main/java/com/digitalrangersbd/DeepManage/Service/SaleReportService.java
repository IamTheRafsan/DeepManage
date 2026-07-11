package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.SaleReportItemDto;
import com.digitalrangersbd.DeepManage.Dto.SaleReportResponseDto;
import com.digitalrangersbd.DeepManage.Dto.SaleReportSaleDto;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import com.digitalrangersbd.DeepManage.Entity.SaleItem;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleReturnRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class SaleReportService {

    private final SaleRepository saleRepository;
    private final SaleReturnRepository saleReturnRepository;
    private final RoleAuthorization roleAuthorization;

    public SaleReportService(
            SaleRepository saleRepository,
            SaleReturnRepository saleReturnRepository,
            RoleAuthorization roleAuthorization
    ) {
        this.saleRepository = saleRepository;
        this.saleReturnRepository = saleReturnRepository;
        this.roleAuthorization = roleAuthorization;
    }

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
            Long paymentTypeId,
            String reference
    ) {
        checkPermission();

        List<Sale> sales = saleRepository.findSaleReportByFilters(
                startDate,
                endDate,
                outletId,
                customerId,
                soldById,
                productId,
                paymentTypeId,
                reference
        );

        return buildReport(sales);
    }

    private SaleReportResponseDto buildReport(List<Sale> sales) {
        SaleReportResponseDto report = new SaleReportResponseDto();

        List<SaleReportSaleDto> saleDtos = new ArrayList<>();

        BigDecimal grossRevenue = BigDecimal.ZERO;
        BigDecimal returnRevenue = BigDecimal.ZERO;
        BigDecimal netRevenue = BigDecimal.ZERO;

        double soldQuantity = 0.0;
        double returnedQuantity = 0.0;
        double netQuantity = 0.0;

        long totalReturns = 0;

        for (Sale sale : sales) {
            SaleReportSaleDto saleDto = mapToSaleReportSaleDto(sale);

            saleDtos.add(saleDto);

            grossRevenue = grossRevenue.add(saleDto.getGrossRevenue());
            returnRevenue = returnRevenue.add(saleDto.getReturnRevenue());
            netRevenue = netRevenue.add(saleDto.getNetRevenue());

            soldQuantity += saleDto.getGrossQuantity();
            returnedQuantity += saleDto.getReturnedQuantity();
            netQuantity += saleDto.getNetQuantity();

            if (saleDto.getReturnedQuantity() > 0) {
                totalReturns++;
            }
        }

        report.setTotalSales((long) sales.size());
        report.setTotalReturns(totalReturns);

        report.setGrossRevenue(grossRevenue);
        report.setReturnRevenue(returnRevenue);
        report.setNetRevenue(netRevenue);

        report.setSoldQuantity(soldQuantity);
        report.setReturnedQuantity(returnedQuantity);
        report.setNetQuantity(netQuantity);

        report.setSales(saleDtos);

        return report;
    }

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

        BigDecimal saleGrossRevenue = BigDecimal.ZERO;
        BigDecimal saleReturnRevenue = BigDecimal.ZERO;
        BigDecimal saleNetRevenue = BigDecimal.ZERO;

        double saleGrossQuantity = 0.0;
        double saleReturnedQuantity = 0.0;
        double saleNetQuantity = 0.0;

        if (sale.getSaleItem() != null) {
            for (SaleItem item : sale.getSaleItem()) {
                SaleReportItemDto itemDto = mapToSaleReportItemDto(item);

                itemDtos.add(itemDto);

                saleGrossRevenue = saleGrossRevenue.add(itemDto.getGrossTotal());
                saleReturnRevenue = saleReturnRevenue.add(itemDto.getReturnTotal());
                saleNetRevenue = saleNetRevenue.add(itemDto.getNetTotal());

                saleGrossQuantity += itemDto.getSoldQuantity();
                saleReturnedQuantity += itemDto.getReturnedQuantity();
                saleNetQuantity += itemDto.getNetQuantity();
            }
        }

        dto.setGrossRevenue(saleGrossRevenue);
        dto.setReturnRevenue(saleReturnRevenue);
        dto.setNetRevenue(saleNetRevenue);

        dto.setGrossQuantity(saleGrossQuantity);
        dto.setReturnedQuantity(saleReturnedQuantity);
        dto.setNetQuantity(saleNetQuantity);

        dto.setItems(itemDtos);

        return dto;
    }

    private SaleReportItemDto mapToSaleReportItemDto(SaleItem item) {
        SaleReportItemDto dto = new SaleReportItemDto();

        dto.setId(item.getId());

        BigDecimal price = item.getPrice();
        double soldQuantity = item.getQuantity();

        Double returnedQuantityValue =
                saleReturnRepository.sumReturnedQuantityBySaleItemId(item.getId());

        double returnedQuantity = returnedQuantityValue != null
                ? returnedQuantityValue
                : 0.0;

        double netQuantity = soldQuantity - returnedQuantity;

        BigDecimal grossTotal = price.multiply(BigDecimal.valueOf(soldQuantity));
        BigDecimal returnTotal = price.multiply(BigDecimal.valueOf(returnedQuantity));
        BigDecimal netTotal = grossTotal.subtract(returnTotal);

        dto.setPrice(price);

        dto.setSoldQuantity(soldQuantity);
        dto.setReturnedQuantity(returnedQuantity);
        dto.setNetQuantity(netQuantity);

        dto.setGrossTotal(grossTotal);
        dto.setReturnTotal(returnTotal);
        dto.setNetTotal(netTotal);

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

    private String getFullName(String firstName, String lastName) {
        String first = firstName != null ? firstName : "";
        String last = lastName != null ? lastName : "";

        return (first + " " + last).trim();
    }
}