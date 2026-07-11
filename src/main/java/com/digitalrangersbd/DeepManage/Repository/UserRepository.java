package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.User;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.validation.constraints.Email;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface UserRepository extends JpaRepository<User, String> {

    boolean existsByEmail(String email);

    boolean existsByMobile(String mobile);

    boolean existsById(String user_id);

    Optional<User> findByEmail(String email);

    Optional<User> findByMobile(String mobile);

    List<User> findByDeletedFalse();
    Page<User> findByDeletedFalse(Pageable pageable);

    @Query("SELECT u FROM User u " +
            "LEFT JOIN FETCH u.role r " +
            "LEFT JOIN FETCH r.permission " +
            "WHERE u.user_id = :userId")
    Optional<User> findByIdWithPermissions(@Param("userId") String userId);

}
