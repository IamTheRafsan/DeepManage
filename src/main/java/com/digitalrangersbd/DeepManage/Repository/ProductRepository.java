package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Enum.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsByCode(String code);
    boolean existsById(Long id);

    List<Product> findByDeletedFalse();
    Page<Product> findByDeletedFalse(Pageable pageable);

    boolean existsByCodeAndIdNot(String code, Long id);

    Optional<Product> findByBarcodeAndDeletedFalse(String barcode);

    @Query("SELECT p FROM Product p WHERE p.deleted = false AND (:categoryId IS NULL OR p.category.id = :categoryId)")
    Page<Product> findFilteredProducts(@Param("categoryId") Long categoryId, Pageable pageable);

    // Stock report queries
    List<Product> findByDeletedFalseAndBrandId(Long brandId);

    List<Product> findByDeletedFalseAndCategoryId(Long categoryId);

    List<Product> findByDeletedFalseAndStatus(ProductStatus status);

    List<Product> findByDeletedFalseAndBrandIdAndCategoryId(Long brandId, Long categoryId);

    List<Product> findByDeletedFalseAndStockLessThan(Float threshold);

    List<Product> findByDeletedFalseAndStock(Float stock);

}
