package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.StockAdjustmentReportDto;
import com.digitalrangersbd.DeepManage.Dto.StockReportDto;
import com.digitalrangersbd.DeepManage.Enum.ProductStatus;
import com.digitalrangersbd.DeepManage.Enum.StockAdjustmentStatus;
import com.digitalrangersbd.DeepManage.Service.StockReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/stock-report")
public class StockReportController {

    private final StockReportService stockReportService;

    public StockReportController(StockReportService stockReportService) {
        this.stockReportService = stockReportService;
    }

    // ========== PRODUCT STOCK ENDPOINTS ==========

    //View all products stock report (summary)
    @GetMapping("/products/all")
    public ResponseEntity<StockReportDto> getAllProductsStockReport() {
        try {
            return ResponseEntity.ok(stockReportService.getAllProductsStockReport());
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

    //Stock report by brand
    @GetMapping("/products/by-brand/{brandId}")
    public ResponseEntity<StockReportDto> getStockByBrand(@PathVariable Long brandId) {
        try {
            return ResponseEntity.ok(stockReportService.getStockByBrand(brandId));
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

    //Stock report by category
    @GetMapping("/products/by-category/{categoryId}")
    public ResponseEntity<StockReportDto> getStockByCategory(@PathVariable Long categoryId) {
        try {
            return ResponseEntity.ok(stockReportService.getStockByCategory(categoryId));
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

    //Stock report by product status
    @GetMapping("/products/by-status/{status}")
    public ResponseEntity<StockReportDto> getStockByStatus(@PathVariable ProductStatus status) {
        try {
            return ResponseEntity.ok(stockReportService.getStockByStatus(status));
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

    //Stock report by brand + category (combined)
    @GetMapping("/products/by-brand-category")
    public ResponseEntity<StockReportDto> getStockByBrandAndCategory(
            @RequestParam Long brandId,
            @RequestParam Long categoryId) {
        try {
            return ResponseEntity.ok(stockReportService.getStockByBrandAndCategory(brandId, categoryId));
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

    //Low stock report (products below threshold)
    @GetMapping("/products/low-stock")
    public ResponseEntity<StockReportDto> getLowStockReport(
            @RequestParam(defaultValue = "10") Float threshold) {
        try {
            return ResponseEntity.ok(stockReportService.getLowStockReport(threshold));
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

    //Out of stock report (products with stock = 0)
    @GetMapping("/products/out-of-stock")
    public ResponseEntity<StockReportDto> getOutOfStockReport() {
        try {
            return ResponseEntity.ok(stockReportService.getOutOfStockReport());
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

    // ========== STOCK ADJUSTMENT ENDPOINTS ==========

    //View all stock adjustments report (summary)
    @GetMapping("/adjustments/all")
    public ResponseEntity<StockAdjustmentReportDto> getAllAdjustmentsReport() {
        try {
            return ResponseEntity.ok(stockReportService.getAllAdjustmentsReport());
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

    //Stock adjustments report by date range
    @GetMapping("/adjustments/by-date")
    public ResponseEntity<StockAdjustmentReportDto> getAdjustmentsByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        try {
            return ResponseEntity.ok(stockReportService.getAdjustmentsByDateRange(startDate, endDate));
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

    //Stock adjustments report by warehouse
    @GetMapping("/adjustments/by-warehouse/{warehouseId}")
    public ResponseEntity<StockAdjustmentReportDto> getAdjustmentsByWarehouse(@PathVariable Long warehouseId) {
        try {
            return ResponseEntity.ok(stockReportService.getAdjustmentsByWarehouse(warehouseId));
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

    //Stock adjustments report by outlet
    @GetMapping("/adjustments/by-outlet/{outletId}")
    public ResponseEntity<StockAdjustmentReportDto> getAdjustmentsByOutlet(@PathVariable Long outletId) {
        try {
            return ResponseEntity.ok(stockReportService.getAdjustmentsByOutlet(outletId));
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

    //Stock adjustments report by adjustment type
    @GetMapping("/adjustments/by-type/{type}")
    public ResponseEntity<StockAdjustmentReportDto> getAdjustmentsByType(@PathVariable StockAdjustmentStatus type) {
        try {
            return ResponseEntity.ok(stockReportService.getAdjustmentsByType(type));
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

    //Stock adjustments report by product
    @GetMapping("/adjustments/by-product/{productId}")
    public ResponseEntity<StockAdjustmentReportDto> getAdjustmentsByProduct(@PathVariable Long productId) {
        try {
            return ResponseEntity.ok(stockReportService.getAdjustmentsByProduct(productId));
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

    //Stock adjustments report by user
    @GetMapping("/adjustments/by-user/{userId}")
    public ResponseEntity<StockAdjustmentReportDto> getAdjustmentsByUser(@PathVariable String userId) {
        try {
            return ResponseEntity.ok(stockReportService.getAdjustmentsByUser(userId));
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

    //Stock adjustments report by date range + warehouse (combined)
    @GetMapping("/adjustments/by-date-warehouse")
    public ResponseEntity<StockAdjustmentReportDto> getAdjustmentsByDateRangeAndWarehouse(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long warehouseId) {
        try {
            return ResponseEntity.ok(stockReportService.getAdjustmentsByDateRangeAndWarehouse(startDate, endDate, warehouseId));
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

    //Stock adjustments report by date range + outlet (combined)
    @GetMapping("/adjustments/by-date-outlet")
    public ResponseEntity<StockAdjustmentReportDto> getAdjustmentsByDateRangeAndOutlet(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long outletId) {
        try {
            return ResponseEntity.ok(stockReportService.getAdjustmentsByDateRangeAndOutlet(startDate, endDate, outletId));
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

    //Stock adjustments report by date range + adjustment type (combined)
    @GetMapping("/adjustments/by-date-type")
    public ResponseEntity<StockAdjustmentReportDto> getAdjustmentsByDateRangeAndType(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam StockAdjustmentStatus type) {
        try {
            return ResponseEntity.ok(stockReportService.getAdjustmentsByDateRangeAndType(startDate, endDate, type));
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
