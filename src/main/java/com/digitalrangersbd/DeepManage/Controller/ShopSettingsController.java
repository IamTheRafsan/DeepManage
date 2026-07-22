package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Entity.ShopSettings;
import com.digitalrangersbd.DeepManage.Service.ShopSettingsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/shop-settings")
@CrossOrigin("*")
public class ShopSettingsController {

    @Autowired
    private ShopSettingsService shopSettingsService;

    @GetMapping
    public ResponseEntity<ShopSettings> getSettings() {
        return ResponseEntity.ok(shopSettingsService.getSettings());
    }

    @PostMapping
    public ResponseEntity<ShopSettings> saveSettings(@RequestBody ShopSettings settings) {
        return ResponseEntity.ok(shopSettingsService.saveSettings(settings));
    }
}
