package com.stockai.ai;

import com.stockai.entity.Product;
import com.stockai.entity.StockMovement;
import com.stockai.entity.Alert;
import com.stockai.repository.StockMovementRepository;
import com.stockai.service.AlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class AnomalyDetector {

    private final StockMovementRepository movementRepository;
    private final AlertService alertService;

    // Thresholds for different anomaly types
    private static final double Z_SCORE_THRESHOLD = 2.5;
    private static final double MODIFIED_Z_THRESHOLD = 3.0;
    private static final double IQR_MULTIPLIER = 1.5;
    private static final double TREND_CHANGE_THRESHOLD = 0.5;
    private static final double PATTERN_DEVIATION_THRESHOLD = 2.0;

    // Cache for learned patterns
    private final Map<Long, double[]> productPatterns = new HashMap<>();
    private final Map<Long, Double> productBaselines = new HashMap<>();

    public List<AnomalyResult> detectAnomalies(Product product, int lookbackDays) {
        List<AnomalyResult> anomalies = new ArrayList<>();

        LocalDateTime since = LocalDateTime.now().minusDays(lookbackDays);
        List<StockMovement> movements = movementRepository.findByProductAndDateRange(
                product.getId(), since, LocalDateTime.now());

        if (movements.size() < 7) {
            log.debug("Not enough data for anomaly detection on product {}", product.getSku());
            return anomalies;
        }

        // Multi-method anomaly detection
        anomalies.addAll(detectStatisticalAnomalies(product, movements));
        anomalies.addAll(detectPatternAnomalies(product, movements));
        anomalies.addAll(detectTrendAnomalies(product, movements));
        anomalies.addAll(detectContextualAnomalies(product, movements));

        // Deduplicate and score anomalies
        return consolidateAnomalies(anomalies);
    }

    // Statistical anomaly detection using multiple methods
    private List<AnomalyResult> detectStatisticalAnomalies(Product product, List<StockMovement> movements) {
        List<AnomalyResult> anomalies = new ArrayList<>();

        Map<StockMovement.MovementType, List<StockMovement>> byType = movements.stream()
                .collect(Collectors.groupingBy(StockMovement::getType));

        for (Map.Entry<StockMovement.MovementType, List<StockMovement>> entry : byType.entrySet()) {
            List<Double> quantities = entry.getValue().stream()
                    .map(m -> (double) m.getQuantity())
                    .collect(Collectors.toList());

            if (quantities.size() < 5) continue;

            // Use DescriptiveStatistics for robust calculations
            DescriptiveStatistics stats = new DescriptiveStatistics();
            quantities.forEach(stats::addValue);

            double mean = stats.getMean();
            double stdDev = stats.getStandardDeviation();
            double median = stats.getPercentile(50);
            double q1 = stats.getPercentile(25);
            double q3 = stats.getPercentile(75);
            double iqr = q3 - q1;

            // Calculate MAD (Median Absolute Deviation) for robust detection
            double mad = calculateMAD(quantities, median);

            for (StockMovement movement : entry.getValue()) {
                double value = movement.getQuantity();
                AnomalyScore score = new AnomalyScore();

                // Method 1: Z-Score
                if (stdDev > 0) {
                    double zScore = Math.abs((value - mean) / stdDev);
                    if (zScore > Z_SCORE_THRESHOLD) {
                        score.addScore("Z-Score", zScore / Z_SCORE_THRESHOLD);
                    }
                }

                // Method 2: Modified Z-Score (using MAD)
                if (mad > 0) {
                    double modifiedZ = 0.6745 * Math.abs(value - median) / mad;
                    if (modifiedZ > MODIFIED_Z_THRESHOLD) {
                        score.addScore("Modified-Z", modifiedZ / MODIFIED_Z_THRESHOLD);
                    }
                }

                // Method 3: IQR Method
                double lowerBound = q1 - IQR_MULTIPLIER * iqr;
                double upperBound = q3 + IQR_MULTIPLIER * iqr;
                if (value < lowerBound || value > upperBound) {
                    double deviation = value < lowerBound ?
                            (lowerBound - value) / iqr : (value - upperBound) / iqr;
                    score.addScore("IQR", deviation);
                }

                // Method 4: Percentile-based detection
                double percentile = calculatePercentile(quantities, value);
                if (percentile < 2 || percentile > 98) {
                    score.addScore("Percentile", percentile < 2 ? (2 - percentile) / 2 : (percentile - 98) / 2);
                }

                // If anomaly detected by multiple methods, it's more reliable
                if (score.isAnomaly()) {
                    String severity = score.getTotalScore() > 3 ? "CRITICAL" :
                            (score.getTotalScore() > 2 ? "HIGH" : "WARNING");

                    AnomalyResult anomaly = AnomalyResult.builder()
                            .movementId(movement.getId())
                            .productId(product.getId())
                            .productName(product.getName())
                            .movementType(movement.getType().name())
                            .quantity(movement.getQuantity())
                            .expectedRange(String.format("%.0f - %.0f", lowerBound, upperBound))
                            .zScore(Math.round(score.getTotalScore() * 100.0) / 100.0)
                            .severity(severity)
                            .detectedAt(movement.getCreatedAt())
                            .anomalyType("STATISTICAL")
                            .detectionMethods(score.getMethods())
                            .confidenceScore(score.getConfidence())
                            .description(generateStatisticalDescription(movement, mean, score))
                            .build();

                    anomalies.add(anomaly);

                    // Create alert for significant anomalies
                    if (score.getTotalScore() > 2) {
                        createAnomalyAlert(product, anomaly);
                    }
                }
            }
        }

        return anomalies;
    }

    // Pattern-based anomaly detection
    private List<AnomalyResult> detectPatternAnomalies(Product product, List<StockMovement> movements) {
        List<AnomalyResult> anomalies = new ArrayList<>();

        // Learn weekly pattern
        double[] weeklyPattern = learnWeeklyPattern(product.getId(), movements);
        productPatterns.put(product.getId(), weeklyPattern);

        // Calculate baseline
        double baseline = movements.stream()
                .mapToInt(StockMovement::getQuantity)
                .average()
                .orElse(0);
        productBaselines.put(product.getId(), baseline);

        // Group by day of week and check for pattern violations
        Map<DayOfWeek, List<StockMovement>> byDayOfWeek = movements.stream()
                .collect(Collectors.groupingBy(m -> m.getCreatedAt().getDayOfWeek()));

        for (Map.Entry<DayOfWeek, List<StockMovement>> entry : byDayOfWeek.entrySet()) {
            int dayIndex = entry.getKey().getValue() - 1;
            double expectedFactor = weeklyPattern[dayIndex];
            double expectedValue = baseline * expectedFactor;

            for (StockMovement movement : entry.getValue()) {
                double deviation = Math.abs(movement.getQuantity() - expectedValue) /
                        (expectedValue > 0 ? expectedValue : 1);

                if (deviation > PATTERN_DEVIATION_THRESHOLD) {
                    AnomalyResult anomaly = AnomalyResult.builder()
                            .movementId(movement.getId())
                            .productId(product.getId())
                            .productName(product.getName())
                            .movementType(movement.getType().name())
                            .quantity(movement.getQuantity())
                            .expectedRange(String.format("%.0f (pattern)", expectedValue))
                            .zScore(Math.round(deviation * 100.0) / 100.0)
                            .severity(deviation > 3 ? "HIGH" : "WARNING")
                            .detectedAt(movement.getCreatedAt())
                            .anomalyType("PATTERN")
                            .detectionMethods(List.of("Weekly Pattern Analysis"))
                            .confidenceScore(Math.min(0.9, 0.5 + deviation * 0.1))
                            .description(String.format(
                                    "Deviation de %.0f%% par rapport au pattern du %s",
                                    deviation * 100, entry.getKey().toString()))
                            .build();

                    anomalies.add(anomaly);
                }
            }
        }

        return anomalies;
    }

    // Trend-based anomaly detection
    private List<AnomalyResult> detectTrendAnomalies(Product product, List<StockMovement> movements) {
        List<AnomalyResult> anomalies = new ArrayList<>();

        if (movements.size() < 14) return anomalies;

        // Sort by date
        List<StockMovement> sorted = movements.stream()
                .sorted(Comparator.comparing(StockMovement::getCreatedAt))
                .collect(Collectors.toList());

        // Calculate rolling averages
        int windowSize = 7;
        List<Double> rollingAverages = new ArrayList<>();

        for (int i = windowSize; i <= sorted.size(); i++) {
            double avg = sorted.subList(i - windowSize, i).stream()
                    .mapToInt(StockMovement::getQuantity)
                    .average()
                    .orElse(0);
            rollingAverages.add(avg);
        }

        // Detect trend changes
        for (int i = 1; i < rollingAverages.size(); i++) {
            double prevAvg = rollingAverages.get(i - 1);
            double currAvg = rollingAverages.get(i);

            if (prevAvg > 0) {
                double change = (currAvg - prevAvg) / prevAvg;

                if (Math.abs(change) > TREND_CHANGE_THRESHOLD) {
                    StockMovement triggerMovement = sorted.get(windowSize + i - 1);
                    String direction = change > 0 ? "HAUSSE" : "BAISSE";

                    AnomalyResult anomaly = AnomalyResult.builder()
                            .movementId(triggerMovement.getId())
                            .productId(product.getId())
                            .productName(product.getName())
                            .movementType("TREND_CHANGE")
                            .quantity(triggerMovement.getQuantity())
                            .expectedRange(String.format("%.0f -> %.0f", prevAvg, currAvg))
                            .zScore(Math.round(Math.abs(change) * 100.0) / 100.0)
                            .severity(Math.abs(change) > 1.0 ? "HIGH" : "WARNING")
                            .detectedAt(triggerMovement.getCreatedAt())
                            .anomalyType("TREND")
                            .detectionMethods(List.of("Rolling Average Analysis"))
                            .confidenceScore(Math.min(0.95, 0.6 + Math.abs(change) * 0.2))
                            .description(String.format(
                                    "Changement de tendance %s de %.0f%% detecte",
                                    direction, Math.abs(change) * 100))
                            .build();

                    anomalies.add(anomaly);
                }
            }
        }

        return anomalies;
    }

    // Contextual anomaly detection (considering day, time, seasonality)
    private List<AnomalyResult> detectContextualAnomalies(Product product, List<StockMovement> movements) {
        List<AnomalyResult> anomalies = new ArrayList<>();

        // Group by context (weekday vs weekend, time of day)
        Map<String, List<StockMovement>> byContext = movements.stream()
                .collect(Collectors.groupingBy(this::getContext));

        for (Map.Entry<String, List<StockMovement>> entry : byContext.entrySet()) {
            String context = entry.getKey();
            List<Double> contextQuantities = entry.getValue().stream()
                    .map(m -> (double) m.getQuantity())
                    .collect(Collectors.toList());

            if (contextQuantities.size() < 3) continue;

            DescriptiveStatistics stats = new DescriptiveStatistics();
            contextQuantities.forEach(stats::addValue);

            double mean = stats.getMean();
            double stdDev = stats.getStandardDeviation();

            for (StockMovement movement : entry.getValue()) {
                if (stdDev > 0) {
                    double zScore = Math.abs((movement.getQuantity() - mean) / stdDev);

                    if (zScore > Z_SCORE_THRESHOLD) {
                        AnomalyResult anomaly = AnomalyResult.builder()
                                .movementId(movement.getId())
                                .productId(product.getId())
                                .productName(product.getName())
                                .movementType(movement.getType().name())
                                .quantity(movement.getQuantity())
                                .expectedRange(String.format("%.0f +/- %.0f (%s)",
                                        mean, stdDev * 2, context))
                                .zScore(Math.round(zScore * 100.0) / 100.0)
                                .severity(zScore > 3.5 ? "HIGH" : "WARNING")
                                .detectedAt(movement.getCreatedAt())
                                .anomalyType("CONTEXTUAL")
                                .detectionMethods(List.of("Context-Aware Analysis"))
                                .confidenceScore(Math.min(0.9, 0.5 + zScore * 0.1))
                                .description(String.format(
                                        "Valeur inhabituelle pour le contexte '%s' (Z=%.2f)",
                                        context, zScore))
                                .build();

                        anomalies.add(anomaly);
                    }
                }
            }
        }

        return anomalies;
    }

    public DemandAnomalyResult detectDemandSpike(Product product) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime weekAgo = now.minusDays(7);
        LocalDateTime monthAgo = now.minusDays(30);

        List<StockMovement> recentMovements = movementRepository.findByProductAndDateRange(
                product.getId(), weekAgo, now);
        List<StockMovement> historicalMovements = movementRepository.findByProductAndDateRange(
                product.getId(), monthAgo, weekAgo);

        double recentAvg = calculateDailyAverage(recentMovements, 7);
        double historicalAvg = calculateDailyAverage(historicalMovements, 23);

        if (historicalAvg == 0) {
            return null;
        }

        double changePercent = ((recentAvg - historicalAvg) / historicalAvg) * 100;

        // Dynamic threshold based on historical variability
        double historicalStdDev = calculateStdDev(historicalMovements);
        double dynamicThreshold = Math.max(30, 50 + (historicalStdDev / historicalAvg * 20));

        if (Math.abs(changePercent) > dynamicThreshold) {
            String type = changePercent > 0 ? "SPIKE" : "DROP";
            Alert.AlertType alertType = changePercent > 0
                    ? Alert.AlertType.DEMAND_SPIKE
                    : Alert.AlertType.DEMAND_DROP;

            Alert.AlertSeverity severity = Math.abs(changePercent) > 100 ?
                    Alert.AlertSeverity.CRITICAL : Alert.AlertSeverity.WARNING;

            alertService.createAlert(
                    alertType,
                    severity,
                    (changePercent > 0 ? "Pic de demande: " : "Chute de demande: ") + product.getName(),
                    String.format("Changement de %.1f%% detecte sur les 7 derniers jours " +
                            "(moyenne: %.1f -> %.1f)", changePercent, historicalAvg, recentAvg),
                    product
            );

            return DemandAnomalyResult.builder()
                    .productId(product.getId())
                    .productName(product.getName())
                    .type(type)
                    .recentAverage(Math.round(recentAvg * 100.0) / 100.0)
                    .historicalAverage(Math.round(historicalAvg * 100.0) / 100.0)
                    .changePercent(Math.round(changePercent * 100.0) / 100.0)
                    .confidence(Math.min(0.95, 0.6 + Math.abs(changePercent) / 200))
                    .trend(changePercent > 0 ? "INCREASING" : "DECREASING")
                    .build();
        }

        return null;
    }

    // Helper methods

    private double calculateMAD(List<Double> values, double median) {
        List<Double> deviations = values.stream()
                .map(v -> Math.abs(v - median))
                .sorted()
                .collect(Collectors.toList());

        int n = deviations.size();
        return n % 2 == 0 ?
                (deviations.get(n / 2 - 1) + deviations.get(n / 2)) / 2 :
                deviations.get(n / 2);
    }

    private double calculatePercentile(List<Double> values, double value) {
        long below = values.stream().filter(v -> v < value).count();
        return (below * 100.0) / values.size();
    }

    private double[] learnWeeklyPattern(Long productId, List<StockMovement> movements) {
        double[] pattern = new double[7];
        int[] counts = new int[7];

        for (StockMovement m : movements) {
            int dayIndex = m.getCreatedAt().getDayOfWeek().getValue() - 1;
            pattern[dayIndex] += m.getQuantity();
            counts[dayIndex]++;
        }

        double totalAvg = movements.stream()
                .mapToInt(StockMovement::getQuantity)
                .average()
                .orElse(1);

        for (int i = 0; i < 7; i++) {
            if (counts[i] > 0) {
                double dayAvg = pattern[i] / counts[i];
                pattern[i] = totalAvg > 0 ? dayAvg / totalAvg : 1.0;
            } else {
                pattern[i] = 1.0;
            }
            pattern[i] = Math.max(0.5, Math.min(1.5, pattern[i]));
        }

        return pattern;
    }

    private String getContext(StockMovement movement) {
        DayOfWeek day = movement.getCreatedAt().getDayOfWeek();
        boolean isWeekend = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
        int hour = movement.getCreatedAt().getHour();
        String timeOfDay = hour < 12 ? "MORNING" : (hour < 18 ? "AFTERNOON" : "EVENING");

        return (isWeekend ? "WEEKEND" : "WEEKDAY") + "_" + timeOfDay;
    }

    private double calculateDailyAverage(List<StockMovement> movements, int days) {
        int total = movements.stream()
                .filter(m -> m.getType() == StockMovement.MovementType.OUT)
                .mapToInt(StockMovement::getQuantity)
                .sum();
        return (double) total / days;
    }

    private double calculateStdDev(List<StockMovement> movements) {
        if (movements.size() < 2) return 0;

        double mean = movements.stream()
                .mapToInt(StockMovement::getQuantity)
                .average()
                .orElse(0);

        double variance = movements.stream()
                .mapToDouble(m -> Math.pow(m.getQuantity() - mean, 2))
                .average()
                .orElse(0);

        return Math.sqrt(variance);
    }

    private List<AnomalyResult> consolidateAnomalies(List<AnomalyResult> anomalies) {
        // Group by movement ID and merge
        Map<Long, List<AnomalyResult>> byMovement = anomalies.stream()
                .filter(a -> a.getMovementId() != null)
                .collect(Collectors.groupingBy(AnomalyResult::getMovementId));

        List<AnomalyResult> consolidated = new ArrayList<>();

        for (Map.Entry<Long, List<AnomalyResult>> entry : byMovement.entrySet()) {
            List<AnomalyResult> group = entry.getValue();

            if (group.size() == 1) {
                consolidated.add(group.get(0));
            } else {
                // Merge multiple detections into one with higher confidence
                AnomalyResult first = group.get(0);
                Set<String> allMethods = new HashSet<>();
                double maxScore = 0;
                String maxSeverity = "WARNING";

                for (AnomalyResult a : group) {
                    allMethods.addAll(a.getDetectionMethods());
                    maxScore = Math.max(maxScore, a.getZScore());
                    if ("CRITICAL".equals(a.getSeverity()) ||
                            ("HIGH".equals(a.getSeverity()) && !"CRITICAL".equals(maxSeverity))) {
                        maxSeverity = a.getSeverity();
                    }
                }

                // Higher confidence when multiple methods agree
                double confidence = Math.min(0.98, 0.5 + group.size() * 0.15);

                consolidated.add(AnomalyResult.builder()
                        .movementId(first.getMovementId())
                        .productId(first.getProductId())
                        .productName(first.getProductName())
                        .movementType(first.getMovementType())
                        .quantity(first.getQuantity())
                        .expectedRange(first.getExpectedRange())
                        .zScore(maxScore)
                        .severity(maxSeverity)
                        .detectedAt(first.getDetectedAt())
                        .anomalyType("MULTI_METHOD")
                        .detectionMethods(new ArrayList<>(allMethods))
                        .confidenceScore(confidence)
                        .description(String.format(
                                "Anomalie detectee par %d methodes: %s",
                                group.size(), String.join(", ", allMethods)))
                        .build());
            }
        }

        // Add non-movement-based anomalies
        anomalies.stream()
                .filter(a -> a.getMovementId() == null)
                .forEach(consolidated::add);

        return consolidated;
    }

    private void createAnomalyAlert(Product product, AnomalyResult anomaly) {
        Alert.AlertSeverity severity = "CRITICAL".equals(anomaly.getSeverity()) ?
                Alert.AlertSeverity.CRITICAL :
                ("HIGH".equals(anomaly.getSeverity()) ?
                        Alert.AlertSeverity.WARNING : Alert.AlertSeverity.INFO);

        alertService.createAlert(
                Alert.AlertType.ANOMALY_DETECTED,
                severity,
                "Anomalie detectee: " + product.getName(),
                anomaly.getDescription() + String.format(" (Confiance: %.0f%%)",
                        anomaly.getConfidenceScore() * 100),
                product
        );
    }

    private String generateStatisticalDescription(StockMovement movement, double mean,
                                                   AnomalyScore score) {
        String direction = movement.getQuantity() > mean ? "superieure" : "inferieure";
        return String.format(
                "Mouvement de %d unites, valeur %s a la moyenne (%.0f). " +
                        "Detecte par: %s. Score: %.2f",
                movement.getQuantity(), direction, mean,
                String.join(", ", score.getMethods()), score.getTotalScore()
        );
    }

    // Inner class for scoring
    private static class AnomalyScore {
        private final Map<String, Double> scores = new HashMap<>();

        void addScore(String method, double score) {
            scores.put(method, score);
        }

        boolean isAnomaly() {
            return scores.size() >= 2 || scores.values().stream().anyMatch(s -> s > 1.5);
        }

        double getTotalScore() {
            return scores.values().stream().mapToDouble(d -> d).sum();
        }

        List<String> getMethods() {
            return new ArrayList<>(scores.keySet());
        }

        double getConfidence() {
            // More methods = higher confidence
            double methodBonus = scores.size() * 0.15;
            double scoreBonus = Math.min(0.3, getTotalScore() * 0.05);
            return Math.min(0.95, 0.4 + methodBonus + scoreBonus);
        }
    }

    @lombok.Builder
    @lombok.Data
    public static class AnomalyResult {
        private Long movementId;
        private Long productId;
        private String productName;
        private String movementType;
        private Integer quantity;
        private String expectedRange;
        private Double zScore;
        private String severity;
        private LocalDateTime detectedAt;
        private String anomalyType;
        private List<String> detectionMethods;
        private Double confidenceScore;
        private String description;
    }

    @lombok.Builder
    @lombok.Data
    public static class DemandAnomalyResult {
        private Long productId;
        private String productName;
        private String type;
        private Double recentAverage;
        private Double historicalAverage;
        private Double changePercent;
        private Double confidence;
        private String trend;
    }
}
