package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Entity.Brand;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Enum.TenantStatus;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.Repository.BrandRepository;
import com.digitalrangersbd.DeepManage.Repository.TenantRepository;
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

/**
 * What a query sees when no tenant is bound to the thread.
 *
 * <p>{@link TenantContext} promises to fail closed: with nothing set it hands
 * Hibernate the {@code UNSCOPED} sentinel, "deliberately one no real tenant can
 * hold, so a tenant-scoped query that escapes a request context returns
 * <em>nothing</em> instead of returning <em>everything</em>".
 *
 * <p>It did the opposite. {@code TenantIdentifierResolver.isRoot} returned
 * {@code true} for that sentinel, and Hibernate omits the tenant restriction
 * entirely for a root tenant — so an unbound {@code findAll} returned every
 * business's rows and an unbound {@code findById} returned whatever row had
 * that id. The sentinel was not a filter that matched nothing; it was a
 * bypass.
 *
 * <p>Nothing in the request path relied on it: {@code JwtAuthFilter} binds the
 * tenant and rejects a token without one. It mattered for everything else —
 * a permitted endpoint, an error handler, or any future code that touches a
 * repository off the request thread.
 */
@SpringBootTest
@ActiveProfiles("test")
class UnscopedAccessTest {

    @Autowired TenantRepository tenantRepository;
    @Autowired BrandRepository brandRepository;
    @Autowired TransactionTemplate tx;

    private String tenantA;
    private String tenantB;
    private Long brandOfA;

    @BeforeEach
    void seedTwoBusinesses() {
        tenantA = UUID.randomUUID().toString();
        tenantB = UUID.randomUUID().toString();

        tx.executeWithoutResult(status -> {
            tenantRepository.save(tenant(tenantA, "unscoped-a-" + tenantA.substring(0, 6)));
            tenantRepository.save(tenant(tenantB, "unscoped-b-" + tenantB.substring(0, 6)));
        });

        brandOfA = TenantContext.runAs(tenantA,
                () -> tx.execute(status -> brandRepository.save(brand("A-Brand")).getId()));
        TenantContext.runAs(tenantB,
                () -> tx.executeWithoutResult(status -> brandRepository.save(brand("B-Brand"))));

        TenantContext.clear();
    }

    @AfterEach
    void unbind() {
        TenantContext.clear();
    }

    @Test
    void listingWithNoTenantBoundReturnsNothing() {
        List<Brand> visible = tx.execute(status -> brandRepository.findAll());

        assertThat(visible)
                .as("a query with no tenant bound must not see any business's rows")
                .isEmpty();
    }

    @Test
    void lookupByIdWithNoTenantBoundReturnsNothing() {
        Optional<Brand> found = tx.execute(status -> brandRepository.findById(brandOfA));

        assertThat(found)
                .as("an id that exists must still be invisible without a tenant")
                .isEmpty();
    }

    @Test
    void bindingATenantMakesItsOwnRowVisibleAgain() {
        // The counterpart to the two above: the sentinel is what hides the row,
        // not a broken query.
        Optional<Brand> found = TenantContext.runAs(tenantA,
                () -> tx.execute(status -> brandRepository.findById(brandOfA)));

        assertThat(found).isPresent();
        assertThat(found.orElseThrow().getName()).isEqualTo("A-Brand");
    }

    private Tenant tenant(String id, String slug) {
        Tenant tenant = new Tenant();
        tenant.setTenantId(id);
        tenant.setName(slug);
        tenant.setSlug(slug);
        tenant.setStatus(TenantStatus.ACTIVE);
        tenant.setCreatedAt(Instant.now());
        tenant.setUpdatedAt(Instant.now());
        return tenant;
    }

    private Brand brand(String name) {
        Brand brand = new Brand();
        brand.setName(name);
        brand.setCode(name + "-" + UUID.randomUUID().toString().substring(0, 6));
        return brand;
    }
}
