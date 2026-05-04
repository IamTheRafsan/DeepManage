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

    //Overall Profit & Loss report (all-time)
    @GetMapping("/all")
    public ResponseEntity<ProfitLossReportDto> getOverallProfitLoss() {
        try {
            return ResponseEntity.ok(profitLossReportService.getOverallProfitLoss());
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

    //Profit & Loss report by date range
    @GetMapping("/by-date")
    public ResponseEntity<ProfitLossReportDto> getProfitLossByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        try {
            return ResponseEntity.ok(profitLossReportService.getProfitLossByDateRange(startDate, endDate));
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

    //Profit & Loss report by outlet
    @GetMapping("/by-outlet/{outletId}")
    public ResponseEntity<ProfitLossReportDto> getProfitLossByOutlet(@PathVariable Long outletId) {
        try {
            return ResponseEntity.ok(profitLossReportService.getProfitLossByOutlet(outletId));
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

    //Profit & Loss report by date range + outlet (combined)
    @GetMapping("/by-date-outlet")
    public ResponseEntity<ProfitLossReportDto> getProfitLossByDateRangeAndOutlet(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long outletId) {
        try {
            return ResponseEntity.ok(profitLossReportService.getProfitLossByDateRangeAndOutlet(startDate, endDate, outletId));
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
