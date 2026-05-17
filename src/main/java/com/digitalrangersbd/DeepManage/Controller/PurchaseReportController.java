package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.PurchaseReportDto;
import com.digitalrangersbd.DeepManage.Dto.PurchaseReportResponseDto;
import com.digitalrangersbd.DeepManage.Service.PurchaseReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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

    // View all purchase report (summary)
    @GetMapping("/all")
    public ResponseEntity<PurchaseReportResponseDto> getAllPurchaseReport() {
        try {
            return ResponseEntity.ok(purchaseReportService.getAllPurchaseReport());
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

    // Purchase report by date range
    @GetMapping("/by-date")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        try {
            return ResponseEntity.ok(purchaseReportService.getPurchaseByDateRange(startDate, endDate));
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

    // Purchase report by warehouse
    @GetMapping("/by-warehouse/{warehouseId}")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseByWarehouse(@PathVariable Long warehouseId) {
        try {
            return ResponseEntity.ok(purchaseReportService.getPurchaseByWarehouse(warehouseId));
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

    // Purchase report by supplier
    @GetMapping("/by-supplier/{supplierId}")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseBySupplier(@PathVariable String supplierId) {
        try {
            return ResponseEntity.ok(purchaseReportService.getPurchaseBySupplier(supplierId));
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

    // Purchase report by purchasedBy (user)
    @GetMapping("/by-purchased-by/{userId}")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseByPurchasedBy(@PathVariable String userId) {
        try {
            return ResponseEntity.ok(purchaseReportService.getPurchaseByPurchasedBy(userId));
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

    // Purchase report by product
    @GetMapping("/by-product/{productId}")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseByProduct(@PathVariable Long productId) {
        try {
            return ResponseEntity.ok(purchaseReportService.getPurchaseByProduct(productId));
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

    // Purchase report by payment type
    @GetMapping("/by-payment-type/{paymentTypeId}")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseByPaymentType(@PathVariable Long paymentTypeId) {
        try {
            return ResponseEntity.ok(purchaseReportService.getPurchaseByPaymentType(paymentTypeId));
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

    // Purchase report by date range + warehouse
    @GetMapping("/by-date-warehouse")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseByDateRangeAndWarehouse(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long warehouseId) {
        try {
            return ResponseEntity.ok(
                    purchaseReportService.getPurchaseByDateRangeAndWarehouse(startDate, endDate, warehouseId)
            );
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

    // Purchase report by date range + supplier
    @GetMapping("/by-date-supplier")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseByDateRangeAndSupplier(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam String supplierId) {
        try {
            return ResponseEntity.ok(
                    purchaseReportService.getPurchaseByDateRangeAndSupplier(startDate, endDate, supplierId)
            );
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

    // Purchase report by date range + purchasedBy
    @GetMapping("/by-date-purchased-by")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseByDateRangeAndPurchasedBy(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam String userId) {
        try {
            return ResponseEntity.ok(
                    purchaseReportService.getPurchaseByDateRangeAndPurchasedBy(startDate, endDate, userId)
            );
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

    // Purchase report by date range + payment type
    @GetMapping("/by-date-payment-type")
    public ResponseEntity<PurchaseReportResponseDto> getPurchaseByDateRangeAndPaymentType(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long paymentTypeId) {
        try {
            return ResponseEntity.ok(
                    purchaseReportService.getPurchaseByDateRangeAndPaymentType(startDate, endDate, paymentTypeId)
            );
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