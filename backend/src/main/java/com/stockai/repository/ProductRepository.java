package com.stockai.repository;

import com.stockai.entity.Product;
import com.stockai.entity.Category;
import com.stockai.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findBySku(String sku);
    Optional<Product> findByBarcode(String barcode);
    boolean existsBySku(String sku);

    List<Product> findByCategory(Category category);
    List<Product> findByCategoryId(Long categoryId);
    List<Product> findBySupplier(Supplier supplier);
    List<Product> findBySupplierId(Long supplierId);

    List<Product> findByActiveTrue();
    List<Product> findByNameContainingIgnoreCase(String name);

    @Query("SELECT p FROM Product p WHERE p.currentStock <= p.minStock AND p.active = true")
    List<Product> findLowStockProducts();

    @Query("SELECT p FROM Product p WHERE p.currentStock <= p.reorderPoint AND p.active = true")
    List<Product> findProductsNeedingReorder();

    @Query("SELECT p FROM Product p WHERE p.currentStock = 0 AND p.active = true")
    List<Product> findOutOfStockProducts();

    @Query("SELECT p FROM Product p WHERE p.currentStock > p.maxStock AND p.active = true")
    List<Product> findOverstockedProducts();

    @Query("SELECT SUM(p.currentStock * p.costPrice) FROM Product p WHERE p.active = true")
    Double getTotalStockValue();

    @Query("SELECT COUNT(p) FROM Product p WHERE p.currentStock <= p.minStock AND p.active = true")
    Long countLowStockProducts();

    @Query("SELECT COUNT(p) FROM Product p WHERE p.currentStock = 0 AND p.active = true")
    Long countOutOfStockProducts();

    @Query("SELECT p.category.name, COUNT(p) FROM Product p WHERE p.active = true GROUP BY p.category.name")
    List<Object[]> countProductsByCategory();
}
