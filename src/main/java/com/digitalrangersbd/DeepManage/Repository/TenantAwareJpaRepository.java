package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.BaseEntity;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.repository.support.JpaEntityInformation;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.lang.NonNull;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Repository base class that closes the one hole {@code @TenantId} leaves open.
 *
 * <p>Hibernate's {@code @TenantId} appends the tenant predicate to JPQL,
 * criteria and derived queries, and populates the column on insert. It does
 * <strong>not</strong> apply to {@code EntityManager.find()} (Hibernate
 * HHH-16626) — and {@code SimpleJpaRepository} implements {@code findById},
 * {@code getReferenceById}, {@code existsById} and {@code delete} in terms of
 * {@code find()}. Left alone, {@code GET /product/5} from one business returns
 * another business's product.
 *
 * <p>This codebase has roughly 160 {@code findById} calls across its services
 * and controllers. Auditing them one by one would fix today's code and not
 * tomorrow's: the next {@code findById} someone writes would reopen the hole,
 * silently, with no failing test. Overriding the base class instead makes every
 * one of those call sites tenant-safe without editing any of them, and makes the
 * safe behaviour the default for code not yet written.
 *
 * <p>Registered once, in {@code DeepManageApplication}:
 * <pre>{@code @EnableJpaRepositories(repositoryBaseClass = TenantAwareJpaRepository.class)}</pre>
 *
 * <p>Entities that do not extend {@link BaseEntity} — {@code Tenant},
 * {@code Account}, {@code Membership} — are platform-level and pass through
 * untouched. They have to: sign-in queries run before any tenant is known.
 */
public class TenantAwareJpaRepository<T, ID> extends SimpleJpaRepository<T, ID> {

    private final EntityManager entityManager;

    /**
     * Name of the id attribute, or {@code null} for an entity with a composite
     * or embedded id. Every entity here has a simple {@code @Id}, but a future
     * composite key must fall back to the inherited behaviour rather than throw.
     */
    private final String idAttributeName;

    private final boolean tenantScoped;

    public TenantAwareJpaRepository(JpaEntityInformation<T, ?> entityInformation,
                                    EntityManager entityManager) {
        super(entityInformation, entityManager);
        this.entityManager = entityManager;
        this.idAttributeName = entityInformation.hasCompositeId()
                ? null
                : entityInformation.getIdAttribute().getName();
        this.tenantScoped = BaseEntity.class.isAssignableFrom(entityInformation.getJavaType());
    }

    /** Whether this repository's entity is filtered by tenant at all. */
    private boolean scoped() {
        return tenantScoped && idAttributeName != null;
    }

    /**
     * Looks the row up with a criteria query rather than {@code find()}, so
     * Hibernate applies the tenant predicate.
     *
     * <p>Returns empty for another tenant's id — indistinguishable from "no such
     * row", which is what a caller in a different business should see. Surfacing
     * 404 rather than 403 also avoids confirming that the id exists at all.
     */
    @Override
    @NonNull
    public Optional<T> findById(@NonNull ID id) {
        if (!scoped()) {
            return super.findById(id);
        }
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<T> query = cb.createQuery(getDomainClass());
        Root<T> root = query.from(getDomainClass());
        query.select(root).where(cb.equal(root.get(idAttributeName), id));

        // Hibernate adds the tenant restriction to this query itself; setMaxResults
        // guards against a duplicate id surviving from before the migration.
        List<T> results = entityManager.createQuery(query).setMaxResults(1).getResultList();
        return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
    }

    @Override
    public boolean existsById(@NonNull ID id) {
        return scoped() ? findById(id).isPresent() : super.existsById(id);
    }

    /**
     * Resolved eagerly for tenant-scoped entities, so a reference to another
     * business's row fails here rather than becoming a lazy proxy that throws
     * somewhere less obvious.
     */
    @Override
    @NonNull
    public T getReferenceById(@NonNull ID id) {
        if (!scoped()) {
            return super.getReferenceById(id);
        }
        return findById(id).orElseThrow(() -> new EntityNotFoundException(
                getDomainClass().getSimpleName() + " " + id + " does not exist in this business."));
    }

    /**
     * {@code SimpleJpaRepository.deleteById} calls {@code findById} then
     * {@code delete}; overriding {@code findById} above already scopes it. This
     * override guards the other direction — a detached entity handed straight to
     * {@code delete()}, whose tenant nobody checked.
     */
    @Override
    @Transactional
    public void delete(@NonNull T entity) {
        if (tenantScoped && entity instanceof BaseEntity row) {
            String owner = row.getTenantId();
            if (owner != null && !owner.equals(TenantContext.getTenantId())) {
                throw new IllegalArgumentException(
                        "Refusing to delete a " + getDomainClass().getSimpleName()
                                + " belonging to a different business.");
            }
        }
        super.delete(entity);
    }
}
