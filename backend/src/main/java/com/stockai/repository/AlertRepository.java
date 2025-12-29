package com.stockai.repository;

import com.stockai.entity.Alert;
import com.stockai.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AlertRepository extends JpaRepository<Alert, Long> {

    List<Alert> findByReadFalseOrderByCreatedAtDesc();
    List<Alert> findByResolvedFalseOrderByCreatedAtDesc();
    List<Alert> findByProduct(Product product);
    List<Alert> findByProductId(Long productId);
    List<Alert> findByType(Alert.AlertType type);
    List<Alert> findBySeverity(Alert.AlertSeverity severity);

    @Query("SELECT a FROM Alert a WHERE a.resolved = false ORDER BY " +
           "CASE a.severity WHEN 'CRITICAL' THEN 1 WHEN 'WARNING' THEN 2 ELSE 3 END, a.createdAt DESC")
    List<Alert> findActiveAlertsBySeverity();

    @Query("SELECT COUNT(a) FROM Alert a WHERE a.resolved = false")
    Long countUnresolvedAlerts();

    @Query("SELECT COUNT(a) FROM Alert a WHERE a.read = false")
    Long countUnreadAlerts();

    @Query("SELECT a.type, COUNT(a) FROM Alert a WHERE a.resolved = false GROUP BY a.type")
    List<Object[]> countUnresolvedByType();

    @Query("SELECT a FROM Alert a WHERE a.product.id = :productId AND a.type = :type AND a.resolved = false")
    List<Alert> findActiveAlertByProductAndType(@Param("productId") Long productId, @Param("type") Alert.AlertType type);
}
