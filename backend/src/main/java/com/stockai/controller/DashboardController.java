package com.stockai.controller;

import com.stockai.dto.DashboardStats;
import com.stockai.entity.Alert;
import com.stockai.entity.Product;
import com.stockai.repository.*;
import com.stockai.service.AlertService;
import com.stockai.service.ProductService;
import com.stockai.service.StockMovementService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final ProductService productService;
    private final AlertService alertService;
    private final StockMovementService movementService;

    @GetMapping("/stats")
    public ResponseEntity<DashboardStats> getStats() {
        // Product stats
        long totalProducts = productRepository.count();
        long totalCategories = categoryRepository.count();
        long totalSuppliers = supplierRepository.count();
        Double totalStockValue = productService.getTotalStockValue();

        // Stock alerts
        Long lowStockCount = productService.countLowStock();
        Long outOfStockCount = productService.countOutOfStock();

        // Alert stats
        Long unreadAlerts = alertService.countUnread();

        // Movement stats
        Long movementsToday = movementService.countMovementsToday();

        // Products by category
        Map<String, Long> productsByCategory = new HashMap<>();
        List<Object[]> categoryStats = productRepository.countProductsByCategory();
        for (Object[] row : categoryStats) {
            String categoryName = row[0] != null ? (String) row[0] : "Uncategorized";
            Long count = (Long) row[1];
            productsByCategory.put(categoryName, count);
        }

        // Movements by type
        Map<String, Long> movementsByType = new HashMap<>();
        LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        List<Object[]> movementStats = movementService.getMovementsByType(startOfDay);
        for (Object[] row : movementStats) {
            String type = row[0].toString();
            Long count = (Long) row[1];
            movementsByType.put(type, count);
        }

        // Critical products
        List<Product> criticalProducts = productService.findLowStock();
        List<DashboardStats.ProductStockInfo> criticalProductInfos = criticalProducts.stream()
                .limit(10)
                .map(p -> DashboardStats.ProductStockInfo.builder()
                        .id(p.getId())
                        .sku(p.getSku())
                        .name(p.getName())
                        .currentStock(p.getCurrentStock())
                        .minStock(p.getMinStock())
                        .status(p.getStockStatus())
                        .build())
                .collect(Collectors.toList());

        // Recent alerts
        List<Alert> recentAlerts = alertService.findActiveByPriority();
        List<DashboardStats.AlertInfo> alertInfos = recentAlerts.stream()
                .limit(10)
                .map(a -> DashboardStats.AlertInfo.builder()
                        .id(a.getId())
                        .type(a.getType().name())
                        .severity(a.getSeverity().name())
                        .title(a.getTitle())
                        .productName(a.getProduct() != null ? a.getProduct().getName() : null)
                        .createdAt(a.getCreatedAt().format(DateTimeFormatter.ISO_DATE_TIME))
                        .build())
                .collect(Collectors.toList());

        DashboardStats stats = DashboardStats.builder()
                .totalProducts(totalProducts)
                .totalCategories(totalCategories)
                .totalSuppliers(totalSuppliers)
                .totalStockValue(totalStockValue != null ? totalStockValue : 0.0)
                .lowStockCount(lowStockCount)
                .outOfStockCount(outOfStockCount)
                .unreadAlerts(unreadAlerts)
                .movementsToday(movementsToday)
                .productsByCategory(productsByCategory)
                .movementsByType(movementsByType)
                .criticalProducts(criticalProductInfos)
                .recentAlerts(alertInfos)
                .build();

        return ResponseEntity.ok(stats);
    }
}
