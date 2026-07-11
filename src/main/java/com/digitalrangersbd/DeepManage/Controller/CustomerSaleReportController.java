package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.CustomerReportDetailsDto;
import com.digitalrangersbd.DeepManage.Dto.CustomerReportSummaryDto;
import com.digitalrangersbd.DeepManage.Service.CustomerSaleReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;

@RestController
@RequestMapping("/customer-report")
public class CustomerSaleReportController {

    private final CustomerSaleReportService customerSaleReportService;

    public CustomerSaleReportController(
            CustomerSaleReportService customerSaleReportService
    ) {
        this.customerSaleReportService = customerSaleReportService;
    }

    // DETAILS REPORT
    @GetMapping("/details")
    public ResponseEntity<Page<CustomerReportDetailsDto>> getCustomerSalesReport(

            @RequestParam(required = false) String customerId,

            @RequestParam(required = false) Long outletId,

            @RequestParam(required = false) Long paymentTypeId,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @PageableDefault(size = 20) Pageable pageable
    ) {

        try {

            Page<CustomerReportDetailsDto> report =
                    customerSaleReportService.getCustomerReportDetails(
                            customerId,
                            outletId,
                            paymentTypeId,
                            startDate,
                            endDate,
                            pageable
                    );

            return ResponseEntity.ok(report);

        } catch (SecurityException e) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        } catch (RuntimeException e) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();

        } catch (Exception e) {

            return ResponseEntity.ok(Page.empty());
        }
    }

    // SUMMARY REPORT
    @GetMapping("/summary")
    public ResponseEntity<Page<CustomerReportSummaryDto>> getCustomerSummaryReport(

            @RequestParam(required = false) String customerId,

            @RequestParam(required = false) Long outletId,

            @RequestParam(required = false) Long paymentTypeId,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @PageableDefault(size = 20) Pageable pageable
    ) {

        try {

            Page<CustomerReportSummaryDto> report =
                    customerSaleReportService.getCustomerSummaryReport(
                            customerId,
                            outletId,
                            paymentTypeId,
                            startDate,
                            endDate,
                            pageable
                    );

            return ResponseEntity.ok(report);

        } catch (SecurityException e) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        } catch (RuntimeException e) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();

        } catch (Exception e) {

            return ResponseEntity.ok(Page.empty());
        }
    }
}