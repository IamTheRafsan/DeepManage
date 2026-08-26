package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.PartyOptionDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierReportDetailsDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierReportSummaryDto;
import com.digitalrangersbd.DeepManage.Service.SupplierReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/supplier-report")
public class SupplierReportController {

    private final SupplierReportService supplierReportService;

    public SupplierReportController(SupplierReportService supplierReportService) {
        this.supplierReportService = supplierReportService;
    }

    @GetMapping("/details")
    public ResponseEntity<List<SupplierReportDetailsDto>> getSupplierReportDetails(
            @RequestParam(required = false) String supplierId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        try {
            List<SupplierReportDetailsDto> report =
                    supplierReportService.getSupplierDetails(
                            supplierId,
                            productId,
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

    @GetMapping("/summary")
    public ResponseEntity<List<SupplierReportSummaryDto>> getSupplierReportSummary(
            @RequestParam(required = false) String supplierId,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        try {
            List<SupplierReportSummaryDto> report =
                    supplierReportService.getSupplierSummary(
                            supplierId,
                            productId,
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

    // PARTY PICKER — distinct suppliers to populate the report's supplier filter.
    // Returns only parties that appear on a purchase, so the dropdown no longer
    // lists customers/staff/admins the way the old /user/view binding did.
    @GetMapping("/suppliers")
    public ResponseEntity<List<PartyOptionDto>> getReportSuppliers() {
        try {
            List<PartyOptionDto> suppliers =
                    supplierReportService.getReportSuppliers();

            return ResponseEntity.ok(suppliers);

        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();

        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();

        } catch (Exception e) {
            return ResponseEntity.ok(Collections.emptyList());
        }
    }
}