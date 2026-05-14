package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.SaleReportResponseDto;
import com.digitalrangersbd.DeepManage.Service.SaleReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long outletId,
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false) String soldById,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long paymentTypeId
    ) {
        return ResponseEntity.ok(
                saleReportService.getSaleReportByFilters(
                        startDate,
                        endDate,
                        outletId,
                        customerId,
                        soldById,
                        productId,
                        paymentTypeId
                )
        );
    }

    //View all sales report (summary)
    @GetMapping("/all")
    public ResponseEntity<SaleReportResponseDto> getAllSalesReport() {
        try {
            return ResponseEntity.ok(saleReportService.getAllSalesReport());
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by date range
    @GetMapping("/by-date")
    public ResponseEntity<SaleReportResponseDto> getSalesByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesByDateRange(startDate, endDate));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by outlet
    @GetMapping("/by-outlet/{outletId}")
    public ResponseEntity<SaleReportResponseDto> getSalesByOutlet(@PathVariable Long outletId) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesByOutlet(outletId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by customer
    @GetMapping("/by-customer/{customerId}")
    public ResponseEntity<SaleReportResponseDto> getSalesByCustomer(@PathVariable String customerId) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesByCustomer(customerId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by salesperson (soldBy)
    @GetMapping("/by-sold-by/{soldById}")
    public ResponseEntity<SaleReportResponseDto> getSalesBySoldBy(@PathVariable String soldById) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesBySoldBy(soldById));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by product
    @GetMapping("/by-product/{productId}")
    public ResponseEntity<SaleReportResponseDto> getSalesByProduct(@PathVariable Long productId) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesByProduct(productId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by payment type
    @GetMapping("/by-payment-type/{paymentTypeId}")
    public ResponseEntity<SaleReportResponseDto> getSalesByPaymentType(@PathVariable Long paymentTypeId) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesByPaymentType(paymentTypeId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by date range + outlet (combined)
    @GetMapping("/by-date-outlet")
    public ResponseEntity<SaleReportResponseDto> getSalesByDateRangeAndOutlet(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long outletId) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesByDateRangeAndOutlet(startDate, endDate, outletId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by date range + customer (combined)
    @GetMapping("/by-date-customer")
    public ResponseEntity<SaleReportResponseDto> getSalesByDateRangeAndCustomer(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam String customerId) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesByDateRangeAndCustomer(startDate, endDate, customerId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by date range + soldBy (combined)
    @GetMapping("/by-date-sold-by")
    public ResponseEntity<SaleReportResponseDto> getSalesByDateRangeAndSoldBy(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam String soldById) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesByDateRangeAndSoldBy(startDate, endDate, soldById));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Sales report by date range + payment type (combined)
    @GetMapping("/by-date-payment-type")
    public ResponseEntity<SaleReportResponseDto> getSalesByDateRangeAndPaymentType(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long paymentTypeId) {
        try {
            return ResponseEntity.ok(saleReportService.getSalesByDateRangeAndPaymentType(startDate, endDate, paymentTypeId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

}
