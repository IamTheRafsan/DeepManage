package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.PurchaseReportResponseDto;
import com.digitalrangersbd.DeepManage.Service.PurchaseReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/purchase-report")
public class PurchaseReportController {

    private final PurchaseReportService purchaseReportService;

    public PurchaseReportController(PurchaseReportService purchaseReportService) {
        this.purchaseReportService = purchaseReportService;
    }

    @GetMapping
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) String supplierId,
            @RequestParam(required = false) String purchasedById,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long paymentTypeId,
            @RequestParam(required = false) String reference
    ) {
        PurchaseReportResponseDto report = purchaseReportService.getPurchaseReportByFilters(
                startDate,
                endDate,
                warehouseId,
                supplierId,
                purchasedById,
                productId,
                paymentTypeId,
                reference
        );

        return ResponseEntity.ok(report);
    }
}
