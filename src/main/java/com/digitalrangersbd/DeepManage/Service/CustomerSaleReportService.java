package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.CustomerReportDetailsDto;
import com.digitalrangersbd.DeepManage.Dto.CustomerReportSummaryDto;
import com.digitalrangersbd.DeepManage.Dto.PartyOptionDto;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class CustomerSaleReportService {

    private final SaleRepository saleRepository;
    private final RoleAuthorization roleAuthorization;

    public CustomerSaleReportService(
            SaleRepository saleRepository,
            RoleAuthorization roleAuthorization
    ) {
        this.saleRepository = saleRepository;
        this.roleAuthorization = roleAuthorization;
    }

    // DETAILS REPORT
    public List<CustomerReportDetailsDto> getCustomerReportDetails(
            String customerId,
            Long outletId,
            Long paymentTypeId,
            LocalDate startDate,
            LocalDate endDate
    ) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException(
                    "User does not have permission to view customer details report."
            );
        }

        return saleRepository.getCustomerReportDetails(
                customerId,
                outletId,
                paymentTypeId,
                startDate,
                endDate
        );
    }

    // SUMMARY REPORT
    public List<CustomerReportSummaryDto> getCustomerSummaryReport(
            String customerId,
            Long outletId,
            Long paymentTypeId,
            LocalDate startDate,
            LocalDate endDate
    ) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException(
                    "User does not have permission to view customer summary report."
            );
        }

        return saleRepository.getCustomerReportSummary(
                customerId,
                outletId,
                paymentTypeId,
                startDate,
                endDate
        );
    }

    // PARTY PICKER — the distinct customers this report can be filtered by.
    // Same permission gate as the report itself: if you can't view the customer
    // report you shouldn't be able to enumerate its customers either.
    public List<PartyOptionDto> getReportCustomers() {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException(
                    "User does not have permission to view the customer report."
            );
        }

        return saleRepository.findDistinctSaleCustomers();
    }
}