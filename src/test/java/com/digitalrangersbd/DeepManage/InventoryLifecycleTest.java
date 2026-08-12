package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;

import com.digitalrangersbd.DeepManage.Entity.Category;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.Warehouse;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.CategoryRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import com.digitalrangersbd.DeepManage.Repository.WarehouseRepository;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import com.digitalrangersbd.DeepManage.Service.StockLedgerService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class InventoryLifecycleTest {

    @Autowired RegistrationService registrationService;
    @Autowired CategoryRepository categoryRepository;
    @Autowired ProductRepository productRepository;
    @Autowired WarehouseRepository warehouseRepository;
    @Autowired StockLedgerService stockLedgerService;
    @Autowired JwtService jwtService;
    @Autowired TransactionTemplate tx;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        UserContext.clear();
    }

    private record Owner(String tenantId, String userId) {}

    private Owner registerBusiness() {
        RegisterDto dto = new RegisterDto();
        dto.setEmail("inventory-owner-" + UUID.randomUUID() + "@test.com");
        dto.setPassword("OwnerPass1");
        dto.setDisplayName("Inventory Owner");
        dto.setBusinessName("Inventory Shop " + UUID.randomUUID());

        AuthResponseDto response = registrationService.register(dto);
        String token = response.accessToken();
        return new Owner(jwtService.extractTenantId(token), jwtService.extractUserId(token));
    }

    @Test
    void productCreationAndStockLedgerQueryWorks() {
        Owner owner = registerBusiness();

        UserContext.setUserId(owner.userId());
        TenantContext.runAs(owner.tenantId(), () -> {
            Category cat = categoryRepository.saveAndFlush(category("Electronics"));
            Product prod = productRepository.saveAndFlush(product("Keyboard", "KB-100", cat));
            
            assertThat(prod.getId()).isNotNull();
            assertThat(prod.getName()).isEqualTo("Keyboard");

            // Ledger query executes cleanly
            var ledgerPage = stockLedgerService.getLedger(
                    null, null, null, null, null, null, null, PageRequest.of(0, 10));
            assertThat(ledgerPage).isNotNull();
            return null;
        });
    }

    private static Category category(String name) {
        Category c = new Category();
        c.setName(name);
        c.setCode(name.toUpperCase());
        return c;
    }

    private static Product product(String name, String code, Category cat) {
        Product p = new Product();
        p.setName(name);
        p.setCode(code);
        p.setCategory(cat);
        p.setCostPrice(BigDecimal.valueOf(50));
        p.setPrice(BigDecimal.valueOf(80));
        return p;
    }
}
