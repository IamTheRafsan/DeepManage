package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Entity.TaxRate;
import com.digitalrangersbd.DeepManage.Service.TaxRateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tax-rates")
@CrossOrigin("*")
public class TaxRateController {

    @Autowired
    private TaxRateService taxRateService;

    @GetMapping
    public ResponseEntity<List<TaxRate>> getAllTaxRates() {
        return ResponseEntity.ok(taxRateService.getAllTaxRates());
    }

    @PostMapping
    public ResponseEntity<TaxRate> createTaxRate(@RequestBody TaxRate taxRate) {
        return ResponseEntity.ok(taxRateService.createTaxRate(taxRate));
    }
}
