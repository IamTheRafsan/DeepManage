package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Enum.ProductStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsByCode(String code);
    boolean existsById(Long id);

    List<Product> findByDeletedFalse();

    boolean existsByCodeAndIdNot(String code, Long id);

    // Stock report queries
    List<Product> findByDeletedFalseAndBrandId(Long brandId);

    List<Product> findByDeletedFalseAndCategoryId(Long categoryId);

    List<Product> findByDeletedFalseAndStatus(ProductStatus status);

    List<Product> findByDeletedFalseAndBrandIdAndCategoryId(Long brandId, Long categoryId);

    List<Product> findByDeletedFalseAndStockLessThan(Float threshold);

    List<Product> findByDeletedFalseAndStock(Float stock);

}
