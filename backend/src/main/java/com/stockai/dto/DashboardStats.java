package com.stockai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardStats {
    private Long totalProducts;
    private Long totalCategories;
    private Long totalSuppliers;
    private Double totalStockValue;
    private Long lowStockCount;
    private Long outOfStockCount;
    private Long unreadAlerts;
    private Long movementsToday;
    private Map<String, Long> productsByCategory;
    private Map<String, Long> movementsByType;
    private List<ProductStockInfo> criticalProducts;
    private List<AlertInfo> recentAlerts;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductStockInfo {
        private Long id;
        private String sku;
        private String name;
        private Integer currentStock;
        private Integer minStock;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AlertInfo {
        private Long id;
        private String type;
        private String severity;
        private String title;
        private String productName;
        private String createdAt;
    }
}
