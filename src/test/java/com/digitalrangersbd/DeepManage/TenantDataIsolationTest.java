package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.TenantStatus;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class TenantDataIsolationTest {

    @Autowired TenantRepository tenantRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired ProductRepository productRepository;
    @Autowired WarehouseRepository warehouseRepository;
    @Autowired OutletRepository outletRepository;
    @Autowired TransactionTemplate tx;

    private String tenantA;
    private String tenantB;

    @BeforeEach
    void setUp() {
        tenantA = UUID.randomUUID().toString();
        tenantB = UUID.randomUUID().toString();

        tx.executeWithoutResult(status -> {
            tenantRepository.save(tenant(tenantA, "Tenant A", "tenant-a-" + tenantA.substring(0, 6)));
            tenantRepository.save(tenant(tenantB, "Tenant B", "tenant-b-" + tenantB.substring(0, 6)));
        });
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        tx.executeWithoutResult(status -> {
            productRepository.deleteAllInBatch();
            categoryRepository.deleteAllInBatch();
            outletRepository.deleteAllInBatch();
            warehouseRepository.deleteAllInBatch();
        });
        tx.executeWithoutResult(status -> {
            tenantRepository.deleteById(tenantA);
            tenantRepository.deleteById(tenantB);
        });
    }

    @Test
    void productIsIsolatedBetweenTenants() {
        TenantContext.setTenantId(tenantA);
        Long productAId = tx.execute(s -> {
            Category cat = categoryRepository.saveAndFlush(category("Cat-A"));
            Product prod = product("Laptop A", "PROD-A", cat);
            return productRepository.saveAndFlush(prod).getId();
        });
        TenantContext.clear();

        TenantContext.setTenantId(tenantB);
        Optional<Product> prodFromB = tx.execute(s -> productRepository.findById(productAId));
        assertThat(prodFromB).isEmpty();

        List<Product> bProducts = tx.execute(s -> productRepository.findAll());
        assertThat(bProducts).isEmpty();
        TenantContext.clear();
    }

    @Test
    void warehouseAndOutletAreIsolatedBetweenTenants() {
        TenantContext.setTenantId(tenantA);
        Long warehouseAId = tx.execute(s -> {
            Warehouse w = new Warehouse();
            w.setName("Central WH A");
            w.setEmail("wh-a@test.com");
            w.setMobile("01700000000");
            w.setArea("Dhaka");
            return warehouseRepository.saveAndFlush(w).getId();
        });
        TenantContext.clear();

        TenantContext.setTenantId(tenantB);
        Optional<Warehouse> whFromB = tx.execute(s -> warehouseRepository.findById(warehouseAId));
        assertThat(whFromB).isEmpty();

        List<Warehouse> bWarehouses = tx.execute(s -> warehouseRepository.findAll());
        assertThat(bWarehouses).isEmpty();
        TenantContext.clear();
    }

    @Test
    void crossTenantDeleteOnProductIsRefused() {
        TenantContext.setTenantId(tenantA);
        Product productA = tx.execute(s -> {
            Category cat = categoryRepository.saveAndFlush(category("Cat-A"));
            return productRepository.saveAndFlush(product("Phone A", "PHONE-A", cat));
        });
        TenantContext.clear();

        TenantContext.setTenantId(tenantB);
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> productRepository.delete(productA)))
                .hasRootCauseInstanceOf(IllegalArgumentException.class);
        TenantContext.clear();
    }

    private static Tenant tenant(String id, String name, String slug) {
        Tenant t = new Tenant();
        t.setTenantId(id);
        t.setName(name);
        t.setSlug(slug);
        t.setStatus(TenantStatus.ACTIVE);
        t.setPlan("STANDARD");
        t.setCreatedAt(Instant.now());
        t.setUpdatedAt(Instant.now());
        return t;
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
        p.setCostPrice(BigDecimal.valueOf(100));
        p.setPrice(BigDecimal.valueOf(150));
        return p;
    }
}
