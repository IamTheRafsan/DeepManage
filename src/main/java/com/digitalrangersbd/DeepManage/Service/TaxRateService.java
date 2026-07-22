package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Entity.TaxRate;
import com.digitalrangersbd.DeepManage.Repository.TaxRateRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TaxRateService {

    @Autowired
    private TaxRateRepository taxRateRepository;

    public List<TaxRate> getAllTaxRates() {
        return taxRateRepository.findAll();
    }

    public TaxRate createTaxRate(TaxRate taxRate) {
        return taxRateRepository.save(taxRate);
    }
}
