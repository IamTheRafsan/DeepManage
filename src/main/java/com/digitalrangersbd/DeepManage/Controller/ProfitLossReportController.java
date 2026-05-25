package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.ProfitLossReportDto;
import com.digitalrangersbd.DeepManage.Service.ProfitLossReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/profit-loss-report")
public class ProfitLossReportController {

    private final ProfitLossReportService profitLossReportService;

    public ProfitLossReportController(ProfitLossReportService profitLossReportService) {
        this.profitLossReportService = profitLossReportService;
    }

    @GetMapping
    public ResponseEntity<ProfitLossReportDto> getProfitLossReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long outletId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long expenseCategoryId,
            @RequestParam(required = false) Long depositCategoryId) {
        try {
            return ResponseEntity.ok(profitLossReportService.getProfitLossReport(
                    startDate, endDate, outletId, warehouseId, expenseCategoryId, depositCategoryId));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
