package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Entity.Brand;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Enum.TenantStatus;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.Repository.BrandRepository;
import com.digitalrangersbd.DeepManage.Repository.TenantRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves that the multi-tenancy implementation actually isolates data.
 *
 * <p>These are the tests that distinguish "working" from "leaking". Each one
 * corresponds to a concrete failure mode described in the plan:
 *
 * <ol>
 *   <li>Unique constraints — two tenants can share a code that was
 *       previously table-wide unique.</li>
 *   <li>Read isolation — a tenant cannot read another tenant's rows by id.</li>
 *   <li>Write attribution — saved rows carry the current tenant automatically.</li>
 *   <li>Aggregates — list queries return only the caller's rows.</li>
 *   <li>Cross-tenant delete guard — deleting another tenant's row is refused.</li>
 * </ol>
 *
 * <p>Uses {@code @SpringBootTest} rather than {@code @DataJpaTest} because the
 * latter slices out the {@code HibernatePropertiesCustomizer} that registers
 * the tenant resolver, and the {@code @EnableJpaRepositories} that installs
 * the tenant-safe repository base class. Without those, multi-tenancy is off.
 *
 * <p>Does NOT use {@code @Transactional} on the class. Hibernate resolves the
 * tenant at session-open time; a Spring-managed {@code @Transactional} session
 * opens before the test method runs, caching the unscoped sentinel. Switching
 * {@code TenantContext} mid-method would not change the already-bound session's
 * tenant, making every assertion a false pass or an unexplained failure.
 * Instead, each test uses {@code TransactionTemplate} to run short transactions
 * with the tenant properly set <em>before</em> the transaction begins.
 */
@SpringBootTest
@ActiveProfiles("test")
class TenantIsolationTest {

    @Autowired TenantRepository tenantRepository;
    @Autowired BrandRepository brandRepository;
    @Autowired TransactionTemplate tx;
    @Autowired EntityManager entityManager;

    private String tenantA;
    private String tenantB;

    @BeforeEach
    void setUp() {
        tenantA = UUID.randomUUID().toString();
        tenantB = UUID.randomUUID().toString();

        // Tenants are not tenant-scoped themselves, so no TenantContext needed.
        tx.executeWithoutResult(status -> {
            tenantRepository.save(tenant(tenantA, "Business A", "biz-a-" + tenantA.substring(0, 6)));
            tenantRepository.save(tenant(tenantB, "Business B", "biz-b-" + tenantB.substring(0, 6)));
        });
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        // deleteAllInBatch executes a single SQL DELETE — no per-entity loading,
        // so the cross-tenant guard in TenantAwareJpaRepository is not triggered.
        tx.executeWithoutResult(status -> brandRepository.deleteAllInBatch());
        tx.executeWithoutResult(status -> {
            tenantRepository.deleteById(tenantA);
            tenantRepository.deleteById(tenantB);
        });
    }

    // ── 1. Unique constraints ─────────────────────────────────────────────────

    @Test
    void twoTenantsCanHaveABrandWithTheSameCode() {
        // Save under tenant A.
        TenantContext.setTenantId(tenantA);
        tx.executeWithoutResult(s -> brandRepository.saveAndFlush(brand("Electronics")));
        TenantContext.clear();

        // Save the same code under tenant B.
        TenantContext.setTenantId(tenantB);
        tx.executeWithoutResult(s -> brandRepository.saveAndFlush(brand("Electronics")));

        // Only B's row is visible in B's scope.
        long count = tx.execute(s -> brandRepository.count());
        assertThat(count).isEqualTo(1);
        TenantContext.clear();
    }

    // ── 2. Read isolation (the findById backdoor) ─────────────────────────────

    @Test
    void findByIdReturnsEmptyForAnotherTenantRow() {
        // Create a brand as tenant A.
        TenantContext.setTenantId(tenantA);
        Long brandAId = tx.execute(s -> brandRepository.saveAndFlush(brand("Acme")).getId());
        TenantContext.clear();

        // Read that brand's id from tenant B — must be invisible.
        TenantContext.setTenantId(tenantB);
        Optional<Brand> result = tx.execute(s -> brandRepository.findById(brandAId));
        assertThat(result).isEmpty();
        TenantContext.clear();
    }

    @Test
    void existsByIdReturnsFalseForAnotherTenantRow() {
        TenantContext.setTenantId(tenantA);
        Long brandAId = tx.execute(s -> brandRepository.saveAndFlush(brand("Acme")).getId());
        TenantContext.clear();

        TenantContext.setTenantId(tenantB);
        boolean exists = tx.execute(s -> brandRepository.existsById(brandAId));
        assertThat(exists).isFalse();
        TenantContext.clear();
    }

    // ── 3. Write attribution ──────────────────────────────────────────────────

    @Test
    void savedRowCarriesCurrentTenantId() {
        TenantContext.setTenantId(tenantA);
        String savedTenantId = tx.execute(s -> brandRepository.saveAndFlush(brand("Acme")).getTenantId());
        assertThat(savedTenantId).isEqualTo(tenantA);
        TenantContext.clear();
    }

    // ── 4. Aggregates — list queries return only the caller's rows ────────────

    @Test
    void findAllReturnsOnlyCurrentTenantRows() {
        TenantContext.setTenantId(tenantA);
        tx.executeWithoutResult(s -> {
            brandRepository.saveAndFlush(brand("A-Brand-1"));
            brandRepository.saveAndFlush(brand("A-Brand-2"));
        });
        TenantContext.clear();

        TenantContext.setTenantId(tenantB);
        tx.executeWithoutResult(s -> brandRepository.saveAndFlush(brand("B-Brand-1")));

        List<Brand> visible = tx.execute(s -> brandRepository.findAll());
        assertThat(visible).hasSize(1);
        assertThat(visible.get(0).getCode()).isEqualTo("B-Brand-1");
        TenantContext.clear();
    }

    @Test
    void countReflectsOnlyCurrentTenant() {
        TenantContext.setTenantId(tenantA);
        tx.executeWithoutResult(s -> {
            brandRepository.saveAndFlush(brand("X"));
            brandRepository.saveAndFlush(brand("Y"));
        });
        TenantContext.clear();

        TenantContext.setTenantId(tenantB);
        tx.executeWithoutResult(s -> brandRepository.saveAndFlush(brand("Z")));

        long count = tx.execute(s -> brandRepository.count());
        assertThat(count).isEqualTo(1);
        TenantContext.clear();
    }

    // ── 5. Cross-tenant delete guard ──────────────────────────────────────────

    @Test
    void deletingAnotherTenantRowIsRefused() {
        TenantContext.setTenantId(tenantA);
        Brand brandA = tx.execute(s -> brandRepository.saveAndFlush(brand("Acme")));
        TenantContext.clear();

        TenantContext.setTenantId(tenantB);
        // Spring wraps the IllegalArgumentException from the repo into
        // InvalidDataAccessApiUsageException — assert the cause chain.
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> brandRepository.delete(brandA)))
                .hasRootCauseInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("different business");
        TenantContext.clear();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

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

    private static Brand brand(String code) {
        Brand b = new Brand();
        b.setName(code);
        b.setCode(code);
        return b;
    }
}
