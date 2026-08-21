package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Entity.TaxRate;
import com.digitalrangersbd.DeepManage.Service.TaxRateService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/tax-rate")
public class TaxRateController {

    private final TaxRateService taxRateService;

    public TaxRateController(TaxRateService taxRateService) {
        this.taxRateService = taxRateService;
    }

    @GetMapping("/view")
    public ResponseEntity<List<TaxRate>> getAllTaxRates() {
        try {
            return ResponseEntity.ok(taxRateService.getAllTaxRates());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/view/{id}")
    public ResponseEntity<TaxRate> getTaxRateById(@PathVariable Long id) {
        try {
            return ResponseEntity.of(taxRateService.getTaxRateById(id));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/add")
    public ResponseEntity<?> createTaxRate(@RequestBody TaxRate taxRate) {
        try {
            TaxRate created = taxRateService.createTaxRate(taxRate);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<?> updateTaxRate(@PathVariable Long id, @RequestBody TaxRate taxRate) {
        try {
            TaxRate updated = taxRateService.updateTaxRate(id, taxRate);
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<?> deleteTaxRate(@PathVariable Long id) {
        try {
            taxRateService.deleteTaxRate(id);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
