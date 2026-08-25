package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Entity.TaxRate;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.TaxRateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class TaxRateService {

    private final TaxRateRepository taxRateRepository;

    public TaxRateService(TaxRateRepository taxRateRepository) {
        this.taxRateRepository = taxRateRepository;
    }

    public List<TaxRate> getAllTaxRates() {
        return taxRateRepository.findByDeletedFalseOrderByIdDesc();
    }

    public Optional<TaxRate> getTaxRateById(Long id) {
        return taxRateRepository.findById(id).filter(t -> !t.isDeleted());
    }

    public TaxRate createTaxRate(TaxRate taxRate) {
        if (taxRate.getRate() == null || taxRate.getRate().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Tax rate must be non-negative.");
        }
        String userId = UserContext.getUserId();
        taxRate.setCreated_date(LocalDate.now());
        taxRate.setCreated_time(LocalTime.now());
        taxRate.setCreated_by_id(userId);
        taxRate.setUpdated_date(LocalDate.now());
        taxRate.setUpdated_time(LocalTime.now());
        if (taxRate.getStatus() == null) {
            taxRate.setStatus("ACTIVE");
        }
        return taxRateRepository.save(taxRate);
    }

    public TaxRate updateTaxRate(Long id, TaxRate updatedTaxRate) {
        String userId = UserContext.getUserId();
        return taxRateRepository.findById(id)
                .map(tax -> {
                    if (updatedTaxRate.getName() != null) tax.setName(updatedTaxRate.getName());
                    if (updatedTaxRate.getRate() != null) {
                        if (updatedTaxRate.getRate().compareTo(BigDecimal.ZERO) < 0) {
                            throw new IllegalArgumentException("Tax rate must be non-negative.");
                        }
                        tax.setRate(updatedTaxRate.getRate());
                    }
                    if (updatedTaxRate.getStatus() != null) tax.setStatus(updatedTaxRate.getStatus());
                    tax.setUpdated_date(LocalDate.now());
                    tax.setUpdated_time(LocalTime.now());
                    tax.setUpdated_by_id(userId);
                    return taxRateRepository.save(tax);
                })
                .orElseThrow(() -> new RuntimeException("Tax rate not found with id " + id));
    }

    public TaxRate deleteTaxRate(Long id) {
        String userId = UserContext.getUserId();
        return taxRateRepository.findById(id)
                .map(tax -> {
                    tax.setDeleted(true);
                    tax.setDeletedById(userId);
                    tax.setDeletedDate(LocalDate.now());
                    tax.setDeletedTime(LocalTime.now());
                    return taxRateRepository.save(tax);
                })
                .orElseThrow(() -> new RuntimeException("Tax rate not found with id " + id));
    }
}
