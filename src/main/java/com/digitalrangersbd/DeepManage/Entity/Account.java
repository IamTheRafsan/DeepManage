package com.digitalrangersbd.DeepManage.Entity;

import com.digitalrangersbd.DeepManage.Enum.AccountStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * A login identity. The only table consulted when someone signs in.
 *
 * <p>Split out from {@link User} because the two answer different questions.
 * {@code User} is a person <em>within</em> one business — and is also how this
 * application stores customers and suppliers, who never log in at all. An
 * {@code Account} is a set of credentials that may hold access to several
 * businesses at once, which is the case this platform has to support (an
 * accountant serving three shops signs in once).
 *
 * <p>Keeping them separate means a password lives in exactly one row. Had
 * credentials stayed on the tenant-scoped {@code User}, an accountant with
 * three businesses would have three password hashes, and changing one would
 * silently leave the other two on the old password.
 *
 * <p>Platform-level, so it does <strong>not</strong> extend {@link BaseEntity}:
 * it precedes any tenant, and sign-in happens before a tenant is known.
 */
@Entity
@Table(name = "account")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Account {

    @Id
    @Column(name = "account_id", length = 36, nullable = false, updatable = false)
    private String accountId;

    /**
     * Unique across the whole platform, unlike {@code User.email}, which becomes
     * unique only within a business.
     */
    @Column(nullable = false, unique = true, length = 190)
    private String email;

    @JsonIgnore
    @Column(nullable = false)
    private String passwordHash;

    private String displayName;

    @Column(name = "phone_number", length = 50)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountStatus status = AccountStatus.ACTIVE;

    @Column(nullable = false)
    private boolean emailVerified = false;

    @Column(updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    private Instant lastLoginAt;

    public boolean isUsable() {
        return status == AccountStatus.ACTIVE;
    }
}
