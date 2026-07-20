package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.ProductStockDto;
import com.digitalrangersbd.DeepManage.Service.StockReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/stock-report")
@RequiredArgsConstructor
public class StockReportController {

    private final StockReportService stockReportService;

    @GetMapping
    public ResponseEntity<Page<ProductStockDto>> getStockReport(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long outletId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String status,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(stockReportService.getStockReport(warehouseId, outletId, categoryId, status, pageable));
    }

    @GetMapping("/dead-stock")
    public ResponseEntity<Page<ProductStockDto>> getDeadStockReport(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long outletId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false, defaultValue = "90") Integer daysThreshold,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(stockReportService.getDeadStockReport(warehouseId, outletId, categoryId, status, daysThreshold, pageable));
    }
}