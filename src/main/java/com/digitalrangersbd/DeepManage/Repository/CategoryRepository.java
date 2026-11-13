package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    boolean existsByCode(String code);

    boolean existsByName(String name);

    boolean existsById(Long id);

    java.util.Optional<Category> findFirstByNameIgnoreCaseAndDeletedFalse(String name);

    List<Category> findByDeletedFalseOrderByIdDesc();

    long countByDeletedFalse();

    Page<Category> findByDeletedTrue(Pageable pageable);

    Page<Category> findByDeletedTrueOrderByIdDesc(Pageable pageable);
}
