package com.stockai.repository;

import com.stockai.entity.StockMovement;
import com.stockai.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    List<StockMovement> findByProduct(Product product);
    List<StockMovement> findByProductId(Long productId);
    List<StockMovement> findByType(StockMovement.MovementType type);

    List<StockMovement> findByProductIdOrderByCreatedAtDesc(Long productId);

    @Query("SELECT m FROM StockMovement m WHERE m.createdAt BETWEEN :start AND :end ORDER BY m.createdAt DESC")
    List<StockMovement> findByDateRange(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT m FROM StockMovement m WHERE m.product.id = :productId AND m.createdAt BETWEEN :start AND :end ORDER BY m.createdAt")
    List<StockMovement> findByProductAndDateRange(
        @Param("productId") Long productId,
        @Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end
    );

    @Query("SELECT m.type, SUM(m.quantity) FROM StockMovement m WHERE m.product.id = :productId AND m.createdAt BETWEEN :start AND :end GROUP BY m.type")
    List<Object[]> getMovementSummaryByProduct(
        @Param("productId") Long productId,
        @Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end
    );

    @Query("SELECT CAST(m.createdAt AS DATE), SUM(CASE WHEN m.type = 'OUT' THEN m.quantity ELSE 0 END) FROM StockMovement m WHERE m.product.id = :productId AND m.createdAt >= :since GROUP BY CAST(m.createdAt AS DATE) ORDER BY CAST(m.createdAt AS DATE)")
    List<Object[]> getDailySalesHistory(@Param("productId") Long productId, @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(m) FROM StockMovement m WHERE m.createdAt >= :since")
    Long countMovementsSince(@Param("since") LocalDateTime since);

    @Query("SELECT m.type, COUNT(m) FROM StockMovement m WHERE m.createdAt >= :since GROUP BY m.type")
    List<Object[]> countMovementsByTypeSince(@Param("since") LocalDateTime since);
}
