package com.stockai.service;

import com.stockai.entity.Alert;
import com.stockai.entity.Product;
import com.stockai.entity.User;
import com.stockai.repository.AlertRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlertService {

    private final AlertRepository alertRepository;

    @Value("${stockai.alert.low-stock-threshold:10}")
    private int lowStockThreshold;

    @Value("${stockai.alert.critical-stock-threshold:5}")
    private int criticalStockThreshold;

    public List<Alert> findAll() {
        return alertRepository.findAll();
    }

    public List<Alert> findUnread() {
        return alertRepository.findByReadFalseOrderByCreatedAtDesc();
    }

    public List<Alert> findUnresolved() {
        return alertRepository.findByResolvedFalseOrderByCreatedAtDesc();
    }

    public List<Alert> findActiveByPriority() {
        return alertRepository.findActiveAlertsBySeverity();
    }

    public Optional<Alert> findById(Long id) {
        return alertRepository.findById(id);
    }

    @Transactional
    public Alert createAlert(Alert.AlertType type, Alert.AlertSeverity severity,
                            String title, String message, Product product) {
        // Check if similar alert already exists
        List<Alert> existing = alertRepository.findActiveAlertByProductAndType(
            product != null ? product.getId() : null, type);

        if (!existing.isEmpty()) {
            log.debug("Alert already exists for product {} and type {}",
                product != null ? product.getSku() : "N/A", type);
            return existing.get(0);
        }

        Alert alert = Alert.builder()
                .type(type)
                .severity(severity)
                .title(title)
                .message(message)
                .product(product)
                .build();

        return alertRepository.save(alert);
    }

    @Transactional
    public void checkStockAlerts(Product product) {
        int stock = product.getCurrentStock();
        Integer minStock = product.getMinStock();
        Integer reorderPoint = product.getReorderPoint();

        // Out of stock
        if (stock == 0) {
            createAlert(
                Alert.AlertType.OUT_OF_STOCK,
                Alert.AlertSeverity.CRITICAL,
                "Rupture de stock: " + product.getName(),
                "Le produit " + product.getSku() + " est en rupture de stock.",
                product
            );
        }
        // Critical stock
        else if (stock <= criticalStockThreshold || (minStock != null && stock <= minStock / 2)) {
            createAlert(
                Alert.AlertType.LOW_STOCK,
                Alert.AlertSeverity.CRITICAL,
                "Stock critique: " + product.getName(),
                "Le stock de " + product.getSku() + " est critique (" + stock + " unites).",
                product
            );
        }
        // Low stock
        else if ((minStock != null && stock <= minStock) || stock <= lowStockThreshold) {
            createAlert(
                Alert.AlertType.LOW_STOCK,
                Alert.AlertSeverity.WARNING,
                "Stock bas: " + product.getName(),
                "Le stock de " + product.getSku() + " est bas (" + stock + " unites).",
                product
            );
        }
        // Reorder point
        else if (reorderPoint != null && stock <= reorderPoint) {
            createAlert(
                Alert.AlertType.REORDER_SUGGESTION,
                Alert.AlertSeverity.INFO,
                "Reapprovisionnement suggere: " + product.getName(),
                "Le produit " + product.getSku() + " a atteint le seuil de reapprovisionnement.",
                product
            );
        }
    }

    @Transactional
    public void markAsRead(Long id) {
        Alert alert = alertRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Alert not found"));
        alert.setRead(true);
        alertRepository.save(alert);
    }

    @Transactional
    public void markAllAsRead() {
        List<Alert> unread = alertRepository.findByReadFalseOrderByCreatedAtDesc();
        unread.forEach(alert -> alert.setRead(true));
        alertRepository.saveAll(unread);
    }

    @Transactional
    public void resolveAlert(Long id, User user) {
        Alert alert = alertRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Alert not found"));
        alert.setResolved(true);
        alert.setResolvedAt(LocalDateTime.now());
        alert.setResolvedBy(user);
        alertRepository.save(alert);
    }

    @Transactional
    public void delete(Long id) {
        alertRepository.deleteById(id);
    }

    public Long countUnread() {
        return alertRepository.countUnreadAlerts();
    }

    public Long countUnresolved() {
        return alertRepository.countUnresolvedAlerts();
    }
}
