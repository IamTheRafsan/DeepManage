package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.CustomerReportDetailsDto;
import com.digitalrangersbd.DeepManage.Dto.CustomerReportSummaryDto;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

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
    public Page<CustomerReportDetailsDto> getCustomerReportDetails(
            String customerId,
            Long outletId,
            Long paymentTypeId,
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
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
                endDate,
                pageable
        );
    }

    // SUMMARY REPORT
    public Page<CustomerReportSummaryDto> getCustomerSummaryReport(
            String customerId,
            Long outletId,
            Long paymentTypeId,
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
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
                endDate,
                pageable
        );
    }
}