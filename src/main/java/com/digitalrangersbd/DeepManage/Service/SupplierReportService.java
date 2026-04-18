package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.SupplierReportDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierReportSummaryDto;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.PurchaseRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class SupplierReportService {

    private final PurchaseRepository purchaseRepository;
    private final RoleAuthorization roleAuthorization;

    public SupplierReportService(PurchaseRepository purchaseRepository,
                                 RoleAuthorization roleAuthorization) {
        this.purchaseRepository = purchaseRepository;
        this.roleAuthorization = roleAuthorization;
    }

    public List<SupplierReportDto> getSupplierReportDetails(
            String supplierId,
            Long productId,
            LocalDate startDate,
            LocalDate endDate
    ) {
        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSupplierReportPermission(userId)) {
            throw new SecurityException("User does not have permission to view supplier report.");
        }

        return purchaseRepository.getSupplierReportDetails(
                supplierId, productId, startDate, endDate
        );
    }

    public List<SupplierReportSummaryDto> getSupplierReportSummary(
            String supplierId,
            Long productId,
            LocalDate startDate,
            LocalDate endDate
    ) {
        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSupplierReportPermission(userId)) {
            throw new SecurityException("User does not have permission to view supplier report summary.");
        }

        return purchaseRepository.getSupplierReportSummary(
                supplierId, productId, startDate, endDate
        );
    }
}
