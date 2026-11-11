package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Login identities. Platform-level and therefore unfiltered — sign-in happens
 * before a tenant is known.
 */
@Repository
public interface AccountRepository extends JpaRepository<Account, String> {

    /** Email is unique platform-wide, so this is the sign-in lookup. */
    Optional<Account> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<Account> findByPhoneNumber(String phoneNumber);

    boolean existsByPhoneNumber(String phoneNumber);

    List<Account> findAllByOrderByCreatedAtDesc();

    @Query("SELECT COUNT(a) FROM Account a WHERE a.lastLoginAt >= :since")
    long countActiveSince(@Param("since") Instant since);
}
