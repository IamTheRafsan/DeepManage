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

    Page<Product> findByDeletedOrderByIdDesc(boolean deleted, Pageable pageable);

    @Query("SELECT p FROM Product p WHERE p.deleted = :deleted " +
           "AND (:searchQuery IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :searchQuery, '%')) " +
           "OR LOWER(p.code) LIKE LOWER(CONCAT('%', :searchQuery, '%'))) " +
           "ORDER BY p.updated_date DESC, p.updated_time DESC, p.id DESC")
    Page<Product> searchProducts(@Param("searchQuery") String searchQuery, @Param("deleted") boolean deleted, Pageable pageable);

    boolean existsByCodeAndIdNot(String code, Long id);

    boolean existsByBarcodeAndDeletedFalse(String barcode);

    Optional<Product> findByBarcodeAndDeletedFalse(String barcode);

    @Query("SELECT p FROM Product p WHERE p.deleted = false AND (:categoryId IS NULL OR p.category.id = :categoryId)")
    Page<Product> findFilteredProducts(@Param("categoryId") Long categoryId, Pageable pageable);

    @Query("""
        SELECT p FROM Product p
        WHERE p.deleted = false
        AND (:categoryId IS NULL OR p.category.id = :categoryId)
        AND p.id NOT IN (
            SELECT si.product.id FROM SaleItem si
            JOIN si.sale s
            WHERE s.deleted = false AND s.saleDate >= :thresholdDate
        )
    """)
    Page<Product> findDeadStockProducts(@Param("categoryId") Long categoryId, @Param("thresholdDate") java.time.LocalDate thresholdDate, Pageable pageable);

    // Stock report queries
    List<Product> findByDeletedFalseAndBrandId(Long brandId);

    List<Product> findByDeletedFalseAndCategoryId(Long categoryId);

    List<Product> findByDeletedFalseAndStatus(ProductStatus status);

    List<Product> findByDeletedFalseAndBrandIdAndCategoryId(Long brandId, Long categoryId);

    List<Product> findByDeletedFalseAndStockLessThan(Float threshold);

    List<Product> findByDeletedFalseAndStock(Float stock);

    long countByDeletedFalse();

    @Query("""
        SELECT p FROM Product p
        WHERE p.deleted = false AND p.stock IS NOT NULL AND p.stock > 0
          AND p.stock < p.minimumStockLevel
    """)
    List<Product> findLowStockProducts();


    Page<Product> findByDeletedTrue(Pageable pageable);
}
