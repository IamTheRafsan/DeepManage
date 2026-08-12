package com.digitalrangersbd.DeepManage.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@MappedSuperclass
public abstract class BaseEntity {

    /**
     * The business this row belongs to.
     *
     * <p>Every entity in this application extends {@code BaseEntity}, so this
     * one field scopes all of them. Hibernate populates it on insert and appends
     * it to the {@code WHERE} clause of every JPQL, criteria and derived query
     * — application code neither sets it nor filters on it.
     *
     * <p>Two gaps this does <em>not</em> cover, both handled elsewhere:
     * <ul>
     *   <li>{@code EntityManager.find()} — and therefore Spring Data's
     *       {@code findById}/{@code delete} — bypasses the tenant predicate
     *       entirely (Hibernate HHH-16626). {@code TenantAwareJpaRepository}
     *       closes that.</li>
     *   <li>Native SQL queries. There are none in this codebase; adding one
     *       means adding the tenant predicate by hand.</li>
     * </ul>
     *
     * <p>Not updatable: a row never moves between businesses.
     */
    @TenantId
    @Column(name = "tenant_id", updatable = false, length = 36)
    private String tenantId;

    @Column(updatable = false)
    private LocalDate created_date;

    @Column(updatable = false)
    private LocalTime created_time;

    @Column(updatable = false)
    private String created_by_id;

    private String created_by_name;

    private LocalDate updated_date;

    private LocalTime updated_time;

    private String updated_by_id;

    private String updated_by_name;

    private boolean deleted = false;

    private String deletedById;

    private String deletedByName;

    private LocalDate deletedDate;

    private LocalTime deletedTime;
}
