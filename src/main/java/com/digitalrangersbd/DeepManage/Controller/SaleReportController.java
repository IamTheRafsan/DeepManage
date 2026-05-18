package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.SaleReportResponseDto;
import com.digitalrangersbd.DeepManage.Service.SaleReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/sale-report")
public class SaleReportController {

    private final SaleReportService saleReportService;

    public SaleReportController(SaleReportService saleReportService) {
        this.saleReportService = saleReportService;
    }

    @GetMapping
    public ResponseEntity<SaleReportResponseDto> getSaleReport(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @RequestParam(required = false) Long outletId,
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false) String soldById,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long paymentTypeId,
            @RequestParam(required = false) String reference
    ) {
        SaleReportResponseDto report = saleReportService.getSaleReportByFilters(
                startDate,
                endDate,
                outletId,
                customerId,
                soldById,
                productId,
                paymentTypeId,
                reference
        );

        return ResponseEntity.ok(report);
    }
}