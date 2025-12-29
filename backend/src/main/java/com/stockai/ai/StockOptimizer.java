package com.stockai.ai;

import com.stockai.entity.Product;
import com.stockai.entity.Supplier;
import com.stockai.entity.StockMovement;
import com.stockai.repository.ProductRepository;
import com.stockai.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class StockOptimizer {

    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final DemandPredictor demandPredictor;

    @Value("${stockai.optimization.safety-stock-days:7}")
    private int safetyStockDays;

    @Value("${stockai.optimization.holding-cost-percent:0.25}")
    private double holdingCostPercent;

    @Value("${stockai.optimization.ordering-cost:50.0}")
    private double defaultOrderingCost;

    // Service level z-scores
    private static final Map<Integer, Double> SERVICE_LEVEL_Z = Map.of(
            90, 1.28,
            95, 1.65,
            98, 2.05,
            99, 2.33
    );

    // Cache for demand statistics
    private final Map<Long, DemandStatistics> demandStatsCache = new HashMap<>();

    public OptimizationResult optimizeStock(Product product) {
        log.debug("Running advanced optimization for product {}", product.getSku());

        // Get demand statistics
        DemandStatistics demandStats = calculateDemandStatistics(product);
        demandStatsCache.put(product.getId(), demandStats);

        var prediction = demandPredictor.predict(product, 30);
        double avgDemand = prediction.getAverageDailyDemand();
        double demandStdDev = demandStats.getStdDev();

        // Get supplier info
        int leadTime = getLeadTime(product);
        double leadTimeVariability = getLeadTimeVariability(product);

        // Calculate optimal service level based on product characteristics
        int targetServiceLevel = determineOptimalServiceLevel(product, demandStats);
        double zScore = SERVICE_LEVEL_Z.getOrDefault(targetServiceLevel, 1.65);

        // Advanced calculations
        int optimalSafetyStock = calculateAdvancedSafetyStock(avgDemand, demandStdDev,
                leadTime, leadTimeVariability, zScore);
        int optimalReorderPoint = calculateDynamicReorderPoint(avgDemand, demandStdDev,
                leadTime, leadTimeVariability, optimalSafetyStock);
        int optimalOrderQuantity = calculateDynamicEOQ(product, avgDemand, demandStats);
        int optimalMaxStock = calculateOptimalMaxStock(optimalReorderPoint, optimalOrderQuantity,
                demandStdDev, leadTime);

        // Calculate costs
        CostAnalysis costAnalysis = performCostAnalysis(product, avgDemand, demandStdDev,
                optimalSafetyStock, optimalOrderQuantity);

        // Calculate fill rate and other KPIs
        double projectedFillRate = calculateProjectedFillRate(product, optimalSafetyStock,
                avgDemand, demandStdDev);
        double inventoryTurnover = calculateInventoryTurnover(avgDemand, product.getCurrentStock());

        // Generate optimization suggestions
        List<String> suggestions = generateAdvancedSuggestions(product, avgDemand, demandStdDev,
                optimalSafetyStock, optimalReorderPoint, optimalOrderQuantity,
                costAnalysis, projectedFillRate, inventoryTurnover, targetServiceLevel);

        return OptimizationResult.builder()
                .productId(product.getId())
                .productName(product.getName())
                .sku(product.getSku())
                .currentStock(product.getCurrentStock())
                .currentMinStock(product.getMinStock())
                .currentMaxStock(product.getMaxStock())
                .currentReorderPoint(product.getReorderPoint())
                .optimalSafetyStock(optimalSafetyStock)
                .optimalReorderPoint(optimalReorderPoint)
                .optimalOrderQuantity(optimalOrderQuantity)
                .optimalMaxStock(optimalMaxStock)
                .averageDailyDemand(Math.round(avgDemand * 100.0) / 100.0)
                .demandVariability(Math.round((demandStdDev / (avgDemand > 0 ? avgDemand : 1)) * 100.0) / 100.0)
                .currentHoldingCost(costAnalysis.getCurrentHoldingCost())
                .optimizedHoldingCost(costAnalysis.getOptimizedHoldingCost())
                .potentialSavings(costAnalysis.getPotentialSavings())
                .projectedFillRate(Math.round(projectedFillRate * 100.0) / 100.0)
                .inventoryTurnover(Math.round(inventoryTurnover * 100.0) / 100.0)
                .targetServiceLevel(targetServiceLevel)
                .suggestions(suggestions)
                .build();
    }

    public List<ReorderSuggestion> generateReorderSuggestions() {
        List<Product> products = productRepository.findProductsNeedingReorder();
        List<ReorderSuggestion> suggestions = new ArrayList<>();

        Map<Long, List<Product>> bySupplier = products.stream()
                .filter(p -> p.getSupplier() != null)
                .collect(Collectors.groupingBy(p -> p.getSupplier().getId()));

        for (Map.Entry<Long, List<Product>> entry : bySupplier.entrySet()) {
            Supplier supplier = entry.getValue().get(0).getSupplier();
            List<ProductOrder> productOrders = new ArrayList<>();
            BigDecimal totalCost = BigDecimal.ZERO;
            int criticalCount = 0;
            int highCount = 0;

            for (Product product : entry.getValue()) {
                var prediction = demandPredictor.predict(product, 30);
                var optimization = optimizeStock(product);

                int quantity = Math.max(prediction.getRecommendedReorderQuantity(),
                        optimization.getOptimalOrderQuantity());

                BigDecimal lineCost = product.getCostPrice() != null
                        ? product.getCostPrice().multiply(BigDecimal.valueOf(quantity))
                        : BigDecimal.ZERO;

                String urgency = prediction.getRiskLevel();
                if ("CRITICAL".equals(urgency)) criticalCount++;
                if ("HIGH".equals(urgency)) highCount++;

                // Calculate days until stockout for prioritization
                int daysUntilStockout = prediction.getDaysUntilStockout() != null ?
                        prediction.getDaysUntilStockout() : 999;

                productOrders.add(ProductOrder.builder()
                        .productId(product.getId())
                        .productName(product.getName())
                        .sku(product.getSku())
                        .currentStock(product.getCurrentStock())
                        .suggestedQuantity(quantity)
                        .unitCost(product.getCostPrice())
                        .lineCost(lineCost)
                        .urgency(urgency)
                        .daysUntilStockout(daysUntilStockout)
                        .averageDailyDemand(prediction.getAverageDailyDemand())
                        .confidence(prediction.getConfidence())
                        .build());

                totalCost = totalCost.add(lineCost);
            }

            // Sort by urgency (critical first, then by days until stockout)
            productOrders.sort((a, b) -> {
                int urgencyCompare = getUrgencyScore(b.getUrgency()) - getUrgencyScore(a.getUrgency());
                if (urgencyCompare != 0) return urgencyCompare;
                return Integer.compare(a.getDaysUntilStockout(), b.getDaysUntilStockout());
            });

            // Calculate order priority
            String orderPriority = criticalCount > 0 ? "CRITICAL" :
                    (highCount > 0 ? "HIGH" : "NORMAL");

            suggestions.add(ReorderSuggestion.builder()
                    .supplierId(supplier.getId())
                    .supplierName(supplier.getName())
                    .supplierEmail(supplier.getEmail())
                    .deliveryDays(supplier.getDeliveryDays())
                    .products(productOrders)
                    .totalProducts(productOrders.size())
                    .totalCost(totalCost)
                    .orderPriority(orderPriority)
                    .criticalProducts(criticalCount)
                    .highPriorityProducts(highCount)
                    .build());
        }

        // Sort suppliers by order priority
        suggestions.sort((a, b) -> {
            int priorityCompare = getUrgencyScore(b.getOrderPriority()) - getUrgencyScore(a.getOrderPriority());
            if (priorityCompare != 0) return priorityCompare;
            return Integer.compare(b.getCriticalProducts(), a.getCriticalProducts());
        });

        return suggestions;
    }

    // Calculate demand statistics from historical data
    private DemandStatistics calculateDemandStatistics(Product product) {
        LocalDateTime since = LocalDateTime.now().minusDays(90);
        List<Object[]> salesHistory = movementRepository.getDailySalesHistory(product.getId(), since);

        DescriptiveStatistics stats = new DescriptiveStatistics();
        for (Object[] row : salesHistory) {
            if (row[1] != null) {
                stats.addValue(((Number) row[1]).doubleValue());
            }
        }

        if (stats.getN() < 7) {
            // Default values if insufficient data
            return new DemandStatistics(3.0, 1.5, 0.5, 0.0);
        }

        double mean = stats.getMean();
        double stdDev = stats.getStandardDeviation();
        double cv = mean > 0 ? stdDev / mean : 0;
        double skewness = stats.getSkewness();

        return new DemandStatistics(mean, stdDev, cv, skewness);
    }

    // Advanced safety stock calculation
    private int calculateAdvancedSafetyStock(double avgDemand, double demandStdDev,
            int leadTime, double leadTimeVariability, double zScore) {
        // Using the combined demand and lead time variability formula:
        // SS = z * sqrt(LT * σd² + d² * σLT²)

        double demandVariance = Math.pow(demandStdDev, 2);
        double leadTimeVariance = Math.pow(leadTimeVariability, 2);

        double combinedVariance = leadTime * demandVariance +
                Math.pow(avgDemand, 2) * leadTimeVariance;

        int safetyStock = (int) Math.ceil(zScore * Math.sqrt(combinedVariance));

        // Apply minimum safety stock based on average demand
        int minSafetyStock = (int) Math.ceil(avgDemand * 2);

        return Math.max(safetyStock, minSafetyStock);
    }

    // Dynamic reorder point calculation
    private int calculateDynamicReorderPoint(double avgDemand, double demandStdDev,
            int leadTime, double leadTimeVariability, int safetyStock) {
        // ROP = (Average demand × Lead time) + Safety stock
        // With adjustment for demand trend

        double leadTimeDemand = avgDemand * leadTime;

        // Add buffer for lead time variability
        double leadTimeBuffer = avgDemand * leadTimeVariability;

        return (int) Math.ceil(leadTimeDemand + leadTimeBuffer + safetyStock);
    }

    // Dynamic EOQ with adjustments
    private int calculateDynamicEOQ(Product product, double avgDemand, DemandStatistics demandStats) {
        // Annual demand
        double annualDemand = avgDemand * 365;

        // Ordering cost - adjust based on supplier rating
        double orderingCost = defaultOrderingCost;
        if (product.getSupplier() != null && product.getSupplier().getRating() != null) {
            // Better rated supplier = potentially more reliable = lower cost adjustment
            if (product.getSupplier().getRating() >= 4.0) {
                orderingCost = Math.max(30, defaultOrderingCost - 10);
            }
        }

        // Holding cost
        double unitCost = product.getCostPrice() != null ?
                product.getCostPrice().doubleValue() : 10.0;
        double holdingCost = unitCost * holdingCostPercent;

        if (holdingCost <= 0) holdingCost = 2.5;

        // Basic EOQ formula: sqrt((2 * D * S) / H)
        double basicEOQ = Math.sqrt((2 * annualDemand * orderingCost) / holdingCost);

        // Adjust for demand variability (higher CV = larger orders for buffer)
        double cvAdjustment = 1 + (demandStats.getCv() * 0.1);
        double adjustedEOQ = basicEOQ * cvAdjustment;

        // Round to practical order quantity
        int eoq = (int) Math.round(adjustedEOQ);

        // Ensure minimum viable order
        int minOrder = (int) Math.ceil(avgDemand * 7); // At least 1 week supply
        return Math.max(minOrder, eoq);
    }

    // Calculate optimal max stock
    private int calculateOptimalMaxStock(int reorderPoint, int orderQuantity,
            double demandStdDev, int leadTime) {
        // Max stock = ROP + Order Quantity + Buffer for variability
        int variabilityBuffer = (int) Math.ceil(demandStdDev * Math.sqrt(leadTime));

        return reorderPoint + orderQuantity + variabilityBuffer;
    }

    // Determine optimal service level based on product characteristics
    private int determineOptimalServiceLevel(Product product, DemandStatistics demandStats) {
        // Higher value products or stable demand = higher service level
        double unitCost = product.getCostPrice() != null ?
                product.getCostPrice().doubleValue() : 10.0;

        // Base service level
        int serviceLevel = 95;

        // Adjust based on cost
        if (unitCost > 100) {
            serviceLevel = 98; // High-value items: higher service
        } else if (unitCost < 10) {
            serviceLevel = 90; // Low-value items: can accept lower service
        }

        // Adjust based on demand stability
        if (demandStats.getCv() > 0.8) {
            serviceLevel = Math.max(90, serviceLevel - 3); // High variability: lower target
        } else if (demandStats.getCv() < 0.3) {
            serviceLevel = Math.min(99, serviceLevel + 2); // Stable demand: higher target
        }

        return serviceLevel;
    }

    // Perform cost analysis
    private CostAnalysis performCostAnalysis(Product product, double avgDemand,
            double demandStdDev, int optimalSafetyStock, int optimalOrderQty) {
        BigDecimal unitCost = product.getCostPrice() != null ?
                product.getCostPrice() : BigDecimal.TEN;

        // Current average inventory
        double currentAvgInventory = product.getCurrentStock() * 0.5;
        if (product.getMaxStock() != null && product.getMinStock() != null) {
            currentAvgInventory = (product.getMaxStock() + product.getMinStock()) / 2.0;
        }

        // Optimal average inventory
        double optimalAvgInventory = optimalSafetyStock + (optimalOrderQty / 2.0);

        // Monthly holding costs
        BigDecimal currentHolding = unitCost
                .multiply(BigDecimal.valueOf(currentAvgInventory))
                .multiply(BigDecimal.valueOf(holdingCostPercent))
                .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);

        BigDecimal optimizedHolding = unitCost
                .multiply(BigDecimal.valueOf(optimalAvgInventory))
                .multiply(BigDecimal.valueOf(holdingCostPercent))
                .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);

        // Potential stockout cost (estimated)
        BigDecimal stockoutRisk = BigDecimal.ZERO;
        if (product.getCurrentStock() < optimalSafetyStock) {
            double stockoutProbability = 0.1 * (optimalSafetyStock - product.getCurrentStock());
            stockoutRisk = unitCost
                    .multiply(BigDecimal.valueOf(avgDemand * stockoutProbability))
                    .multiply(BigDecimal.valueOf(2)); // Assume stockout costs 2x unit cost
        }

        BigDecimal potentialSavings = currentHolding.subtract(optimizedHolding).add(stockoutRisk);

        return new CostAnalysis(currentHolding, optimizedHolding, potentialSavings, stockoutRisk);
    }

    // Calculate projected fill rate
    private double calculateProjectedFillRate(Product product, int safetyStock,
            double avgDemand, double demandStdDev) {
        if (demandStdDev <= 0) return 0.99;

        // Fill rate = 1 - (expected shortfall / expected demand)
        double daysOfSafetyStock = safetyStock / (avgDemand > 0 ? avgDemand : 1);
        double zScore = daysOfSafetyStock / (demandStdDev / (avgDemand > 0 ? avgDemand : 1));

        // Approximate fill rate from z-score
        double fillRate = 0.5 + 0.5 * Math.tanh(zScore / 2);
        return Math.min(0.999, Math.max(0.8, fillRate));
    }

    // Calculate inventory turnover
    private double calculateInventoryTurnover(double avgDemand, int currentStock) {
        if (currentStock <= 0) return 0;

        double annualDemand = avgDemand * 365;
        return annualDemand / currentStock;
    }

    // Generate advanced suggestions
    private List<String> generateAdvancedSuggestions(Product product, double avgDemand,
            double demandStdDev, int optimalSafetyStock, int optimalReorderPoint,
            int optimalOrderQty, CostAnalysis costs, double fillRate,
            double turnover, int serviceLevel) {
        List<String> suggestions = new ArrayList<>();

        // Safety stock suggestions
        if (product.getMinStock() == null || product.getMinStock() < optimalSafetyStock * 0.8) {
            suggestions.add(String.format(
                    "Augmenter le stock minimum a %d unites (niveau de service %d%%)",
                    optimalSafetyStock, serviceLevel));
        } else if (product.getMinStock() > optimalSafetyStock * 1.3) {
            suggestions.add(String.format(
                    "Reduire le stock minimum a %d unites pour optimiser les couts",
                    optimalSafetyStock));
        }

        // Reorder point suggestions
        if (product.getReorderPoint() == null || product.getReorderPoint() != optimalReorderPoint) {
            suggestions.add(String.format(
                    "Definir le point de commande a %d unites", optimalReorderPoint));
        }

        // Order quantity suggestions
        if (product.getReorderQuantity() == null ||
                Math.abs(product.getReorderQuantity() - optimalOrderQty) > optimalOrderQty * 0.2) {
            suggestions.add(String.format(
                    "Quantite de commande optimale (EOQ): %d unites", optimalOrderQty));
        }

        // Current stock analysis
        if (product.getCurrentStock() < optimalSafetyStock) {
            int shortage = optimalSafetyStock - product.getCurrentStock();
            suggestions.add(String.format(
                    "ATTENTION: Stock actuel inferieur au stock de securite optimal de %d unites",
                    shortage));
        } else if (product.getCurrentStock() > optimalReorderPoint + optimalOrderQty * 1.5) {
            suggestions.add("Surstock detecte - Envisager promotions ou reduction des prochaines commandes");
        }

        // Cost optimization
        if (costs.getPotentialSavings().compareTo(BigDecimal.valueOf(10)) > 0) {
            suggestions.add(String.format(
                    "Economies potentielles: %.2f EUR/mois en optimisant les niveaux de stock",
                    costs.getPotentialSavings().doubleValue()));
        }

        // Turnover analysis
        if (turnover < 4) {
            suggestions.add(String.format(
                    "Rotation faible (%.1f/an) - Evaluer la pertinence du produit ou actions commerciales",
                    turnover));
        } else if (turnover > 24) {
            suggestions.add(String.format(
                    "Rotation elevee (%.1f/an) - Surveiller les ruptures et augmenter le stock",
                    turnover));
        }

        // Fill rate
        if (fillRate < 0.95) {
            suggestions.add(String.format(
                    "Taux de service projete: %.1f%% - Augmenter le stock de securite",
                    fillRate * 100));
        }

        // Demand variability
        double cv = demandStdDev / (avgDemand > 0 ? avgDemand : 1);
        if (cv > 0.7) {
            suggestions.add(String.format(
                    "Demande tres variable (CV=%.2f) - Commander plus frequemment en petites quantites",
                    cv));
        }

        if (suggestions.isEmpty()) {
            suggestions.add("Parametres de stock optimaux - Aucune action immediate requise");
        }

        return suggestions;
    }

    // Helper methods
    private int getLeadTime(Product product) {
        if (product.getSupplier() != null && product.getSupplier().getDeliveryDays() != null) {
            return product.getSupplier().getDeliveryDays();
        }
        return 7; // Default
    }

    private double getLeadTimeVariability(Product product) {
        // Estimate lead time variability (standard deviation in days)
        int leadTime = getLeadTime(product);
        return leadTime * 0.2; // Assume 20% variability
    }

    private int getUrgencyScore(String urgency) {
        return switch (urgency) {
            case "CRITICAL" -> 3;
            case "HIGH" -> 2;
            case "MEDIUM" -> 1;
            default -> 0;
        };
    }

    // Inner classes for data
    @lombok.AllArgsConstructor
    @lombok.Data
    private static class DemandStatistics {
        private double mean;
        private double stdDev;
        private double cv;
        private double skewness;
    }

    @lombok.AllArgsConstructor
    @lombok.Data
    private static class CostAnalysis {
        private BigDecimal currentHoldingCost;
        private BigDecimal optimizedHoldingCost;
        private BigDecimal potentialSavings;
        private BigDecimal stockoutRisk;
    }

    @lombok.Builder
    @lombok.Data
    public static class OptimizationResult {
        private Long productId;
        private String productName;
        private String sku;
        private Integer currentStock;
        private Integer currentMinStock;
        private Integer currentMaxStock;
        private Integer currentReorderPoint;
        private Integer optimalSafetyStock;
        private Integer optimalReorderPoint;
        private Integer optimalOrderQuantity;
        private Integer optimalMaxStock;
        private Double averageDailyDemand;
        private Double demandVariability;
        private BigDecimal currentHoldingCost;
        private BigDecimal optimizedHoldingCost;
        private BigDecimal potentialSavings;
        private Double projectedFillRate;
        private Double inventoryTurnover;
        private Integer targetServiceLevel;
        private List<String> suggestions;
    }

    @lombok.Builder
    @lombok.Data
    public static class ReorderSuggestion {
        private Long supplierId;
        private String supplierName;
        private String supplierEmail;
        private Integer deliveryDays;
        private List<ProductOrder> products;
        private Integer totalProducts;
        private BigDecimal totalCost;
        private String orderPriority;
        private Integer criticalProducts;
        private Integer highPriorityProducts;
    }

    @lombok.Builder
    @lombok.Data
    public static class ProductOrder {
        private Long productId;
        private String productName;
        private String sku;
        private Integer currentStock;
        private Integer suggestedQuantity;
        private BigDecimal unitCost;
        private BigDecimal lineCost;
        private String urgency;
        private Integer daysUntilStockout;
        private Double averageDailyDemand;
        private Double confidence;
    }
}
