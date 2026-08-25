package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Outlet;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutletRepository extends JpaRepository<Outlet, Long> {

    boolean existsById(Long id);
    boolean existsByEmail(String email);
    boolean existsByName(String name);

    @org.springframework.data.jpa.repository.Query("SELECT CASE WHEN COUNT(o) > 0 THEN true ELSE false END FROM Outlet o WHERE o.warehouse.id = :warehouseId AND o.deleted = false")
    boolean existsByWarehouse_IdAndDeletedFalse(@org.springframework.data.repository.query.Param("warehouseId") Long warehouseId);


    Page<Outlet> findByDeletedTrue(Pageable pageable);
    java.util.List<Outlet> findByDeletedFalseOrderByIdDesc();
}
