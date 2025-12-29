package com.stockai.repository;

import com.stockai.entity.Prediction;
import com.stockai.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PredictionRepository extends JpaRepository<Prediction, Long> {

    List<Prediction> findByProduct(Product product);
    List<Prediction> findByProductId(Long productId);

    @Query("SELECT p FROM Prediction p WHERE p.product.id = :productId AND p.predictionDate >= :date ORDER BY p.predictionDate")
    List<Prediction> findFuturePredictions(@Param("productId") Long productId, @Param("date") LocalDate date);

    @Query("SELECT p FROM Prediction p WHERE p.product.id = :productId ORDER BY p.createdAt DESC LIMIT 1")
    Optional<Prediction> findLatestPrediction(@Param("productId") Long productId);

    @Query("SELECT p FROM Prediction p WHERE p.daysUntilStockout IS NOT NULL AND p.daysUntilStockout <= :days")
    List<Prediction> findProductsAtRiskOfStockout(@Param("days") Integer days);

    @Query("SELECT p FROM Prediction p WHERE p.suggestedReorderDate <= :date AND p.suggestedReorderDate >= CURRENT_DATE")
    List<Prediction> findUpcomingReorders(@Param("date") LocalDate date);

    void deleteByProductId(Long productId);
}
