package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.CustomerSaleReportDto;
import com.digitalrangersbd.DeepManage.Dto.CustomerSummaryDto;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class CustomerSaleReportService {

    private final SaleRepository saleRepository;
    private final RoleAuthorization roleAuthorization;

    public CustomerSaleReportService(SaleRepository saleRepository,
                                     RoleAuthorization roleAuthorization) {
        this.saleRepository = saleRepository;
        this.roleAuthorization = roleAuthorization;
    }

    public List<CustomerSaleReportDto> getCustomerSalesReport(
            String customerId,
            LocalDate startDate,
            LocalDate endDate
    ) {
        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException("User does not have permission to view customer sales report.");
        }

        return saleRepository.getCustomerSalesReport(customerId, startDate, endDate);
    }

    public List<CustomerSummaryDto> getCustomerSummaryReport(
            LocalDate startDate,
            LocalDate endDate
    ) {
        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException("User does not have permission to view customer summary report.");
        }

        return saleRepository.getCustomerSummaryReport(startDate, endDate);
    }
}