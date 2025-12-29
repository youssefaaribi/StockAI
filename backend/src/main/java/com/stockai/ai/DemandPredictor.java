package com.stockai.ai;

import com.stockai.dto.PredictionResult;
import com.stockai.dto.PredictionResult.DailyPrediction;
import com.stockai.entity.Product;
import com.stockai.entity.StockMovement;
import com.stockai.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.math3.stat.regression.SimpleRegression;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.springframework.beans.factory.annotation.Value;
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
public class DemandPredictor {

    private final StockMovementRepository movementRepository;
    private final AdaptiveLearningEngine learningEngine;

    @Value("${stockai.prediction.history-days:90}")
    private int historyDays;

    @Value("${stockai.optimization.safety-stock-days:7}")
    private int safetyStockDays;

    // Cache pour les facteurs saisonniers appris
    private final Map<Long, double[]> learnedWeeklyPatterns = new HashMap<>();
    private final Map<Long, double[]> learnedMonthlyPatterns = new HashMap<>();

    public PredictionResult predict(Product product, int forecastDays) {
        log.debug("Generating advanced prediction for product {} for {} days", product.getSku(), forecastDays);

        // Get adaptive model parameters
        AdaptiveLearningEngine.ModelParameters modelParams = learningEngine.getModelParameters(product.getId());

        // Get historical sales data
        LocalDateTime since = LocalDateTime.now().minusDays(historyDays);
        List<Object[]> salesHistory = movementRepository.getDailySalesHistory(product.getId(), since);

        // Extract and prepare data
        List<Double> dailySales = extractDailySales(salesHistory);
        Map<LocalDate, Double> salesByDate = extractSalesByDate(salesHistory);

        // Calculate advanced statistics
        DescriptiveStatistics stats = new DescriptiveStatistics();
        dailySales.forEach(stats::addValue);

        double averageDemand = stats.getMean();
        double stdDev = stats.getStandardDeviation();
        double median = stats.getPercentile(50);
        double skewness = stats.getSkewness();

        // Apply multiple prediction models and ensemble them
        double[] trendPrediction = applyTrendAnalysis(dailySales, forecastDays);
        double[] exponentialSmoothing = applyExponentialSmoothing(dailySales, forecastDays);
        double[] movingAveragePrediction = applyWeightedMovingAverage(dailySales, forecastDays);
        double[] holtsMethod = applyHoltsMethod(dailySales, forecastDays);

        // Learn and apply weekly patterns
        double[] weeklyPattern = learnWeeklyPattern(salesByDate, product.getId());
        double[] monthlyPattern = learnMonthlyPattern(salesByDate, product.getId());

        // Calculate model weights based on historical accuracy
        double[] modelWeights = calculateModelWeights(dailySales, trendPrediction,
                exponentialSmoothing, movingAveragePrediction, holtsMethod);

        // Ensemble prediction
        double[] ensemblePrediction = ensembleModels(trendPrediction, exponentialSmoothing,
                movingAveragePrediction, holtsMethod, modelWeights);

        // Calculate confidence based on data quality and model agreement
        double baseConfidence = calculateConfidence(dailySales, trendPrediction,
                exponentialSmoothing, movingAveragePrediction, holtsMethod, stdDev, averageDemand);

        // Adjust confidence based on historical accuracy
        double confidence = learningEngine.getAdjustedConfidence(product.getId(), baseConfidence);

        // Generate daily predictions with seasonality
        List<DailyPrediction> predictions = new ArrayList<>();
        int currentStock = product.getCurrentStock();
        int predictedStock = currentStock;
        Integer daysUntilStockout = null;
        LocalDate stockoutDate = null;

        for (int day = 1; day <= forecastDays; day++) {
            LocalDate date = LocalDate.now().plusDays(day);

            // Apply seasonal adjustments
            double weeklyFactor = weeklyPattern[date.getDayOfWeek().getValue() - 1];
            double monthlyFactor = monthlyPattern[date.getDayOfMonth() <= 10 ? 0 :
                    (date.getDayOfMonth() <= 20 ? 1 : 2)];
            double holidayFactor = getHolidayFactor(date);

            // Combine ensemble prediction with seasonal factors
            double basePrediction = day <= ensemblePrediction.length ?
                    ensemblePrediction[day - 1] : ensemblePrediction[ensemblePrediction.length - 1];
            double adjustedPrediction = basePrediction * weeklyFactor * monthlyFactor * holidayFactor;

            // Apply adaptive learning adjustments
            adjustedPrediction = learningEngine.applyLearnedAdjustments(product.getId(), adjustedPrediction, date);

            // Apply outlier correction
            adjustedPrediction = correctOutliers(adjustedPrediction, averageDemand, stdDev);

            int predictedDemand = (int) Math.max(0, Math.round(adjustedPrediction));
            predictedStock = Math.max(0, predictedStock - predictedDemand);

            // Check for stockout
            if (predictedStock == 0 && daysUntilStockout == null) {
                daysUntilStockout = day;
                stockoutDate = date;
            }

            // Calculate confidence interval
            double intervalWidth = stdDev * (1 + (day * 0.05)); // Wider interval for further days
            double confidenceLow = Math.max(0, adjustedPrediction - intervalWidth * 1.96);
            double confidenceHigh = adjustedPrediction + intervalWidth * 1.96;

            predictions.add(DailyPrediction.builder()
                    .date(date)
                    .predictedDemand(predictedDemand)
                    .predictedStock(predictedStock)
                    .confidenceLow(Math.round(confidenceLow * 100.0) / 100.0)
                    .confidenceHigh(Math.round(confidenceHigh * 100.0) / 100.0)
                    .build());
        }

        // Calculate recommended reorder with safety stock
        int recommendedReorder = calculateSmartReorderQuantity(product, averageDemand, stdDev);
        LocalDate suggestedReorderDate = calculateOptimalReorderDate(product, averageDemand,
                stdDev, currentStock, confidence);

        // Determine risk level with more granularity
        String riskLevel = determineAdvancedRiskLevel(currentStock, averageDemand, stdDev,
                daysUntilStockout, confidence);

        // Generate intelligent recommendations
        List<String> recommendations = generateAdvancedRecommendations(product, averageDemand,
                stdDev, daysUntilStockout, calculateTrend(dailySales), recommendedReorder,
                confidence, skewness);

        return PredictionResult.builder()
                .productId(product.getId())
                .productName(product.getName())
                .sku(product.getSku())
                .currentStock(currentStock)
                .predictions(predictions)
                .daysUntilStockout(daysUntilStockout)
                .stockoutDate(stockoutDate)
                .recommendedReorderQuantity(recommendedReorder)
                .suggestedReorderDate(suggestedReorderDate)
                .averageDailyDemand(Math.round(averageDemand * 100.0) / 100.0)
                .confidence(Math.round(confidence * 100.0) / 100.0)
                .riskLevel(riskLevel)
                .recommendations(recommendations)
                .build();
    }

    private List<Double> extractDailySales(List<Object[]> salesHistory) {
        if (salesHistory.isEmpty()) {
            // Use more realistic default values based on random walk
            List<Double> defaults = new ArrayList<>();
            double base = 3.0;
            Random rand = new Random(42);
            for (int i = 0; i < 14; i++) {
                base = Math.max(1, base + (rand.nextGaussian() * 0.5));
                defaults.add(base);
            }
            return defaults;
        }

        return salesHistory.stream()
                .map(row -> row[1] != null ? ((Number) row[1]).doubleValue() : 0.0)
                .collect(Collectors.toList());
    }

    private Map<LocalDate, Double> extractSalesByDate(List<Object[]> salesHistory) {
        Map<LocalDate, Double> salesByDate = new HashMap<>();
        for (Object[] row : salesHistory) {
            if (row[0] != null && row[1] != null) {
                LocalDate date = ((java.sql.Date) row[0]).toLocalDate();
                double sales = ((Number) row[1]).doubleValue();
                salesByDate.put(date, sales);
            }
        }
        return salesByDate;
    }

    // Exponential Smoothing (Simple)
    private double[] applyExponentialSmoothing(List<Double> data, int forecastDays) {
        if (data.isEmpty()) return new double[forecastDays];

        double alpha = 0.3; // Smoothing factor
        double[] smoothed = new double[data.size() + forecastDays];
        smoothed[0] = data.get(0);

        for (int i = 1; i < data.size(); i++) {
            smoothed[i] = alpha * data.get(i) + (1 - alpha) * smoothed[i - 1];
        }

        // Forecast
        double lastSmoothed = smoothed[data.size() - 1];
        for (int i = 0; i < forecastDays; i++) {
            smoothed[data.size() + i] = lastSmoothed;
        }

        return Arrays.copyOfRange(smoothed, data.size(), smoothed.length);
    }

    // Weighted Moving Average
    private double[] applyWeightedMovingAverage(List<Double> data, int forecastDays) {
        if (data.size() < 3) {
            double avg = data.stream().mapToDouble(d -> d).average().orElse(0);
            double[] result = new double[forecastDays];
            Arrays.fill(result, avg);
            return result;
        }

        int windowSize = Math.min(7, data.size());
        double[] weights = new double[windowSize];
        double weightSum = 0;

        // Exponential weights - more recent = higher weight
        for (int i = 0; i < windowSize; i++) {
            weights[i] = Math.exp(i * 0.3);
            weightSum += weights[i];
        }

        // Normalize weights
        for (int i = 0; i < windowSize; i++) {
            weights[i] /= weightSum;
        }

        double[] result = new double[forecastDays];
        List<Double> recentData = data.subList(Math.max(0, data.size() - windowSize), data.size());

        double weightedAvg = 0;
        for (int i = 0; i < recentData.size(); i++) {
            weightedAvg += recentData.get(i) * weights[i];
        }

        Arrays.fill(result, weightedAvg);
        return result;
    }

    // Holt's Linear Method (Double Exponential Smoothing)
    private double[] applyHoltsMethod(List<Double> data, int forecastDays) {
        if (data.size() < 2) {
            double avg = data.stream().mapToDouble(d -> d).average().orElse(0);
            double[] result = new double[forecastDays];
            Arrays.fill(result, avg);
            return result;
        }

        double alpha = 0.3; // Level smoothing
        double beta = 0.1;  // Trend smoothing

        double level = data.get(0);
        double trend = data.size() > 1 ? data.get(1) - data.get(0) : 0;

        for (int i = 1; i < data.size(); i++) {
            double prevLevel = level;
            level = alpha * data.get(i) + (1 - alpha) * (level + trend);
            trend = beta * (level - prevLevel) + (1 - beta) * trend;
        }

        double[] result = new double[forecastDays];
        for (int i = 0; i < forecastDays; i++) {
            result[i] = Math.max(0, level + (i + 1) * trend);
        }

        return result;
    }

    // Trend Analysis using Linear Regression
    private double[] applyTrendAnalysis(List<Double> data, int forecastDays) {
        if (data.isEmpty()) return new double[forecastDays];

        SimpleRegression regression = new SimpleRegression();
        for (int i = 0; i < data.size(); i++) {
            regression.addData(i, data.get(i));
        }

        double[] result = new double[forecastDays];
        for (int i = 0; i < forecastDays; i++) {
            result[i] = Math.max(0, regression.predict(data.size() + i));
        }

        return result;
    }

    private double calculateTrend(List<Double> data) {
        if (data.size() < 2) return 0;

        SimpleRegression regression = new SimpleRegression();
        for (int i = 0; i < data.size(); i++) {
            regression.addData(i, data.get(i));
        }
        return regression.getSlope();
    }

    // Learn weekly patterns from historical data
    private double[] learnWeeklyPattern(Map<LocalDate, Double> salesByDate, Long productId) {
        if (learnedWeeklyPatterns.containsKey(productId)) {
            return learnedWeeklyPatterns.get(productId);
        }

        double[] pattern = new double[7];
        int[] counts = new int[7];
        double overallAvg = salesByDate.values().stream().mapToDouble(d -> d).average().orElse(1.0);

        for (Map.Entry<LocalDate, Double> entry : salesByDate.entrySet()) {
            int dayIndex = entry.getKey().getDayOfWeek().getValue() - 1;
            pattern[dayIndex] += entry.getValue();
            counts[dayIndex]++;
        }

        // Convert to factors
        for (int i = 0; i < 7; i++) {
            if (counts[i] > 0) {
                double dayAvg = pattern[i] / counts[i];
                pattern[i] = overallAvg > 0 ? dayAvg / overallAvg : 1.0;
            } else {
                pattern[i] = 1.0;
            }
            // Clamp extreme values
            pattern[i] = Math.max(0.5, Math.min(1.5, pattern[i]));
        }

        learnedWeeklyPatterns.put(productId, pattern);
        return pattern;
    }

    // Learn monthly patterns (beginning, middle, end of month)
    private double[] learnMonthlyPattern(Map<LocalDate, Double> salesByDate, Long productId) {
        if (learnedMonthlyPatterns.containsKey(productId)) {
            return learnedMonthlyPatterns.get(productId);
        }

        double[] pattern = new double[3]; // Beginning (1-10), Middle (11-20), End (21-31)
        int[] counts = new int[3];
        double overallAvg = salesByDate.values().stream().mapToDouble(d -> d).average().orElse(1.0);

        for (Map.Entry<LocalDate, Double> entry : salesByDate.entrySet()) {
            int dayOfMonth = entry.getKey().getDayOfMonth();
            int periodIndex = dayOfMonth <= 10 ? 0 : (dayOfMonth <= 20 ? 1 : 2);
            pattern[periodIndex] += entry.getValue();
            counts[periodIndex]++;
        }

        // Convert to factors
        for (int i = 0; i < 3; i++) {
            if (counts[i] > 0) {
                double periodAvg = pattern[i] / counts[i];
                pattern[i] = overallAvg > 0 ? periodAvg / overallAvg : 1.0;
            } else {
                pattern[i] = 1.0;
            }
            pattern[i] = Math.max(0.7, Math.min(1.3, pattern[i]));
        }

        learnedMonthlyPatterns.put(productId, pattern);
        return pattern;
    }

    // Holiday/Special day factor
    private double getHolidayFactor(LocalDate date) {
        // French holidays
        int month = date.getMonthValue();
        int day = date.getDayOfMonth();

        // Major holidays - reduced demand
        if ((month == 12 && day == 25) || (month == 1 && day == 1)) {
            return 0.3;
        }
        // Holiday periods - slightly reduced
        if ((month == 12 && day >= 24) || (month == 8)) {
            return 0.8;
        }
        // Black Friday period - increased demand
        if (month == 11 && day >= 25 && day <= 30) {
            return 1.4;
        }
        // Sales periods - increased demand
        if ((month == 1 && day <= 15) || (month == 7 && day >= 1 && day <= 15)) {
            return 1.2;
        }

        return 1.0;
    }

    // Calculate model weights based on validation performance
    private double[] calculateModelWeights(List<Double> data, double[] trend,
            double[] exp, double[] wma, double[] holts) {
        if (data.size() < 10) {
            return new double[]{0.25, 0.25, 0.25, 0.25};
        }

        // Use last 20% of data for validation
        int validationSize = Math.max(5, data.size() / 5);
        int trainSize = data.size() - validationSize;

        // Calculate errors for each model
        double[] errors = new double[4];

        for (int i = 0; i < validationSize && i < trend.length; i++) {
            double actual = data.get(trainSize + i);
            errors[0] += Math.pow(actual - trend[i], 2);
            errors[1] += Math.pow(actual - exp[i], 2);
            errors[2] += Math.pow(actual - wma[i], 2);
            errors[3] += Math.pow(actual - holts[i], 2);
        }

        // Convert errors to weights (inverse relationship)
        double[] weights = new double[4];
        double totalInverseError = 0;
        for (int i = 0; i < 4; i++) {
            weights[i] = 1.0 / (errors[i] + 1);
            totalInverseError += weights[i];
        }

        // Normalize
        for (int i = 0; i < 4; i++) {
            weights[i] /= totalInverseError;
        }

        return weights;
    }

    // Ensemble multiple models
    private double[] ensembleModels(double[] trend, double[] exp, double[] wma,
            double[] holts, double[] weights) {
        int length = Math.min(Math.min(trend.length, exp.length),
                Math.min(wma.length, holts.length));
        double[] result = new double[length];

        for (int i = 0; i < length; i++) {
            result[i] = weights[0] * trend[i] + weights[1] * exp[i] +
                    weights[2] * wma[i] + weights[3] * holts[i];
        }

        return result;
    }

    // Calculate confidence based on multiple factors
    private double calculateConfidence(List<Double> data, double[] trend, double[] exp,
            double[] wma, double[] holts, double stdDev, double mean) {
        if (data.size() < 7) return 0.5;

        // Factor 1: Data quantity (more data = higher confidence)
        double dataFactor = Math.min(1.0, data.size() / 60.0);

        // Factor 2: Coefficient of Variation (lower = more stable = higher confidence)
        double cv = mean > 0 ? stdDev / mean : 1.0;
        double stabilityFactor = Math.max(0, 1 - cv);

        // Factor 3: Model agreement (models predicting similar values = higher confidence)
        double avgPrediction = (trend[0] + exp[0] + wma[0] + holts[0]) / 4;
        double predictionStd = Math.sqrt(
            (Math.pow(trend[0] - avgPrediction, 2) +
             Math.pow(exp[0] - avgPrediction, 2) +
             Math.pow(wma[0] - avgPrediction, 2) +
             Math.pow(holts[0] - avgPrediction, 2)) / 4
        );
        double agreementFactor = avgPrediction > 0 ?
                Math.max(0, 1 - (predictionStd / avgPrediction)) : 0.5;

        // Weighted combination
        double confidence = 0.3 * dataFactor + 0.4 * stabilityFactor + 0.3 * agreementFactor;
        return Math.max(0.3, Math.min(0.95, confidence));
    }

    // Correct outlier predictions
    private double correctOutliers(double prediction, double mean, double stdDev) {
        double lowerBound = Math.max(0, mean - 3 * stdDev);
        double upperBound = mean + 3 * stdDev;

        if (prediction < lowerBound) return lowerBound;
        if (prediction > upperBound) return upperBound;
        return prediction;
    }

    // Smart reorder quantity calculation
    private int calculateSmartReorderQuantity(Product product, double avgDemand, double stdDev) {
        if (product.getReorderQuantity() != null && product.getReorderQuantity() > 0) {
            return product.getReorderQuantity();
        }

        int leadTime = product.getSupplier() != null && product.getSupplier().getDeliveryDays() != null
                ? product.getSupplier().getDeliveryDays()
                : 7;

        // Safety stock with service level 95% (z = 1.65)
        double zScore = 1.65;
        int safetyStock = (int) Math.ceil(zScore * stdDev * Math.sqrt(leadTime));

        // Lead time demand
        int leadTimeDemand = (int) Math.ceil(avgDemand * leadTime);

        // Add buffer for variability
        int variabilityBuffer = (int) Math.ceil(stdDev * 2);

        return safetyStock + leadTimeDemand + variabilityBuffer;
    }

    // Optimal reorder date calculation
    private LocalDate calculateOptimalReorderDate(Product product, double avgDemand,
            double stdDev, int currentStock, double confidence) {
        if (avgDemand <= 0) {
            return LocalDate.now().plusDays(30);
        }

        int leadTime = product.getSupplier() != null && product.getSupplier().getDeliveryDays() != null
                ? product.getSupplier().getDeliveryDays()
                : 7;

        // Reorder point with safety margin based on confidence
        double safetyMargin = (1 - confidence) * safetyStockDays;
        int reorderPoint = product.getReorderPoint() != null
                ? product.getReorderPoint()
                : (int) Math.ceil(avgDemand * (safetyStockDays + safetyMargin));

        int daysUntilReorder = (int) Math.floor((currentStock - reorderPoint) / avgDemand);

        // Account for lead time - order before reaching reorder point
        int orderDays = Math.max(0, daysUntilReorder - leadTime);

        return LocalDate.now().plusDays(orderDays);
    }

    // Advanced risk level determination
    private String determineAdvancedRiskLevel(int currentStock, double avgDemand, double stdDev,
            Integer daysUntilStockout, double confidence) {
        if (currentStock == 0) return "CRITICAL";
        if (daysUntilStockout != null && daysUntilStockout <= 3) return "CRITICAL";
        if (daysUntilStockout != null && daysUntilStockout <= 7) return "HIGH";

        // Days of supply
        double daysOfSupply = avgDemand > 0 ? currentStock / avgDemand : 999;

        // Adjust risk based on confidence
        double confidenceMultiplier = 2 - confidence; // Lower confidence = higher risk

        if (daysOfSupply <= 7 * confidenceMultiplier) return "HIGH";
        if (daysOfSupply <= 14 * confidenceMultiplier) return "MEDIUM";

        // Check for high variability
        double cv = avgDemand > 0 ? stdDev / avgDemand : 0;
        if (cv > 0.5 && daysOfSupply <= 21) return "MEDIUM";

        return "LOW";
    }

    // Generate advanced recommendations
    private List<String> generateAdvancedRecommendations(Product product, double avgDemand,
            double stdDev, Integer daysUntilStockout, double trend, int recommendedReorder,
            double confidence, double skewness) {
        List<String> recommendations = new ArrayList<>();

        // Urgency recommendations
        if (daysUntilStockout != null && daysUntilStockout <= 3) {
            recommendations.add("URGENT: Rupture imminente dans " + daysUntilStockout +
                    " jours - Commander " + recommendedReorder + " unites immediatement");
        } else if (daysUntilStockout != null && daysUntilStockout <= 7) {
            recommendations.add("ATTENTION: Commander " + recommendedReorder +
                    " unites dans les prochaines 48h");
        }

        // Trend-based recommendations
        if (trend > 0.15) {
            int increasePercent = (int) Math.round(trend / avgDemand * 100);
            recommendations.add("Tendance haussiere (+~" + Math.min(increasePercent, 50) +
                    "%) - Augmenter le stock de securite de 20%");
        } else if (trend < -0.15) {
            int decreasePercent = (int) Math.round(Math.abs(trend) / avgDemand * 100);
            recommendations.add("Tendance baissiere (-~" + Math.min(decreasePercent, 50) +
                    "%) - Reduire les prochaines commandes de 15%");
        }

        // Variability recommendations
        double cv = avgDemand > 0 ? stdDev / avgDemand : 0;
        if (cv > 0.6) {
            recommendations.add("Demande tres variable (CV=" + String.format("%.1f", cv) +
                    ") - Augmenter le stock de securite");
        }

        // Confidence-based recommendations
        if (confidence < 0.5) {
            recommendations.add("Confiance faible (" + String.format("%.0f", confidence * 100) +
                    "%) - Surveiller de pres et ajuster manuellement");
        }

        // Stock level recommendations
        if (product.getMinStock() != null && product.getCurrentStock() <= product.getMinStock()) {
            recommendations.add("Stock sous le seuil minimum - Reapprovisionner en priorite");
        }

        if (product.getMaxStock() != null && product.getCurrentStock() > product.getMaxStock() * 1.2) {
            recommendations.add("Surstock important (+20%) - Envisager promotions ou transferts");
        }

        // Skewness recommendations (demand distribution shape)
        if (skewness > 1.5) {
            recommendations.add("Demande asymetrique - Pics occasionnels possibles, garder du stock tampon");
        }

        if (recommendations.isEmpty()) {
            recommendations.add("Stock optimal - Aucune action immediate requise");
        }

        return recommendations;
    }
}
