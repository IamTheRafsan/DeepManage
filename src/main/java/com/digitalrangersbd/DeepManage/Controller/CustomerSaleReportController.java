package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.CustomerReportDetailsDto;
import com.digitalrangersbd.DeepManage.Dto.CustomerReportSummaryDto;
import com.digitalrangersbd.DeepManage.Dto.PartyOptionDto;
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

    public CustomerSaleReportController(
            CustomerSaleReportService customerSaleReportService
    ) {
        this.customerSaleReportService = customerSaleReportService;
    }

    // DETAILS REPORT
    @GetMapping("/details")
    public ResponseEntity<List<CustomerReportDetailsDto>> getCustomerSalesReport(

            @RequestParam(required = false) String customerId,

            @RequestParam(required = false) Long outletId,

            @RequestParam(required = false) Long paymentTypeId,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate
    ) {

        try {

            List<CustomerReportDetailsDto> report =
                    customerSaleReportService.getCustomerReportDetails(
                            customerId,
                            outletId,
                            paymentTypeId,
                            startDate,
                            endDate
                    );

            return ResponseEntity.ok(report);

        } catch (SecurityException e) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        } catch (RuntimeException e) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();

        } catch (Exception e) {

            return ResponseEntity.ok(Collections.emptyList());
        }
    }

    // SUMMARY REPORT
    @GetMapping("/summary")
    public ResponseEntity<List<CustomerReportSummaryDto>> getCustomerSummaryReport(

            @RequestParam(required = false) String customerId,

            @RequestParam(required = false) Long outletId,

            @RequestParam(required = false) Long paymentTypeId,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate
    ) {

        try {

            List<CustomerReportSummaryDto> report =
                    customerSaleReportService.getCustomerSummaryReport(
                            customerId,
                            outletId,
                            paymentTypeId,
                            startDate,
                            endDate
                    );

            return ResponseEntity.ok(report);

        } catch (SecurityException e) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        } catch (RuntimeException e) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();

        } catch (Exception e) {

            return ResponseEntity.ok(Collections.emptyList());
        }
    }

    // PARTY PICKER — distinct customers to populate the report's customer filter.
    // Returns only people who appear on a sale, so the dropdown no longer lists
    // suppliers/staff/admins the way the old /user/view binding did.
    @GetMapping("/customers")
    public ResponseEntity<List<PartyOptionDto>> getReportCustomers() {

        try {

            List<PartyOptionDto> customers =
                    customerSaleReportService.getReportCustomers();

            return ResponseEntity.ok(customers);

        } catch (SecurityException e) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        } catch (RuntimeException e) {

            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();

        } catch (Exception e) {

            return ResponseEntity.ok(Collections.emptyList());
        }
    }
}