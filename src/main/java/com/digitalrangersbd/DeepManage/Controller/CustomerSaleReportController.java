package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.CustomerSaleReportDto;
import com.digitalrangersbd.DeepManage.Dto.CustomerSummaryDto;
import com.digitalrangersbd.DeepManage.Service.CustomerSaleReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/customer-report")
public class CustomerSaleReportController {

    private final CustomerSaleReportService customerSaleReportService;

    public CustomerSaleReportController(CustomerSaleReportService customerSaleReportService) {
        this.customerSaleReportService = customerSaleReportService;
    }

    @GetMapping("/sales")
    public ResponseEntity<List<CustomerSaleReportDto>> getCustomerSalesReport(
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        try {
            List<CustomerSaleReportDto> report =
                    customerSaleReportService.getCustomerSalesReport(customerId, startDate, endDate);
            return ResponseEntity.ok(report);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        } catch (Exception e) {
            return ResponseEntity.ok(Collections.emptyList());
        }
    }

    @GetMapping("/summary")
    public ResponseEntity<List<CustomerSummaryDto>> getCustomerSummaryReport(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        try {
            List<CustomerSummaryDto> report =
                    customerSaleReportService.getCustomerSummaryReport(startDate, endDate);
            return ResponseEntity.ok(report);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        } catch (Exception e) {
            return ResponseEntity.ok(Collections.emptyList());
        }
    }
}