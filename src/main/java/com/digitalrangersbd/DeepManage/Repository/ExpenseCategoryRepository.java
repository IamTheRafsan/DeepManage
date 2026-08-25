package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.ExpenseCategory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpenseCategoryRepository extends JpaRepository<ExpenseCategory, Long> {

    boolean existsById(Long id);
    boolean existsByNameAndDeletedFalse(String name);
    boolean existsByNameAndDeletedTrue(String name);
    boolean existsByNameAndDeletedFalseAndIdNot(String name, Long id);
    boolean existsByNameAndDeletedTrueAndIdNot(String name, Long id);
    java.util.List<ExpenseCategory> findByDeletedFalseOrderByIdDesc();
}
