package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Entity.ShopSettings;
import com.digitalrangersbd.DeepManage.Repository.ShopSettingsRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ShopSettingsService {

    @Autowired
    private ShopSettingsRepository shopSettingsRepository;

    public ShopSettings getSettings() {
        List<ShopSettings> all = shopSettingsRepository.findAll();
        if(all.isEmpty()) return null;
        return all.get(0);
    }

    public ShopSettings saveSettings(ShopSettings settings) {
        // Typically there is only one shop setting record
        List<ShopSettings> all = shopSettingsRepository.findAll();
        if(!all.isEmpty()) {
            ShopSettings existing = all.get(0);
            existing.setShopName(settings.getShopName());
            existing.setAddress(settings.getAddress());
            existing.setContactNumber(settings.getContactNumber());
            existing.setEmail(settings.getEmail());
            existing.setCurrencySymbol(settings.getCurrencySymbol());
            existing.setLogoUrl(settings.getLogoUrl());
            return shopSettingsRepository.save(existing);
        }
        return shopSettingsRepository.save(settings);
    }
}
