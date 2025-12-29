package com.stockai.ai;

import com.stockai.entity.Product;
import com.stockai.entity.Prediction;
import com.stockai.entity.StockMovement;
import com.stockai.repository.PredictionRepository;
import com.stockai.repository.ProductRepository;
import com.stockai.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Système d'apprentissage adaptatif qui améliore les prédictions au fil du temps
 * en analysant les écarts entre prédictions et réalité.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdaptiveLearningEngine {

    private final PredictionRepository predictionRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;

    // Model parameters that adapt over time
    private final Map<Long, ModelParameters> productModels = new ConcurrentHashMap<>();

    // Accuracy tracking
    private final Map<Long, AccuracyMetrics> productAccuracy = new ConcurrentHashMap<>();

    // Pattern learning
    private final Map<Long, LearnedPatterns> productPatterns = new ConcurrentHashMap<>();

    /**
     * Récupère les paramètres du modèle adaptatif pour un produit
     */
    public ModelParameters getModelParameters(Long productId) {
        return productModels.computeIfAbsent(productId, id -> new ModelParameters());
    }

    /**
     * Récupère les patterns appris pour un produit
     */
    public LearnedPatterns getLearnedPatterns(Long productId) {
        return productPatterns.computeIfAbsent(productId, id -> new LearnedPatterns());
    }

    /**
     * Récupère les métriques de précision pour un produit
     */
    public AccuracyMetrics getAccuracyMetrics(Long productId) {
        return productAccuracy.get(productId);
    }

    /**
     * Enregistre une nouvelle prédiction pour suivi ultérieur
     */
    public void recordPrediction(Long productId, LocalDate date, int predictedDemand, double confidence) {
        ModelParameters params = getModelParameters(productId);
        params.addPrediction(date, predictedDemand, confidence);
    }

    /**
     * Analyse quotidienne des performances et adaptation des modèles
     */
    @Scheduled(cron = "0 0 2 * * *") // Tous les jours à 2h du matin
    public void dailyLearningCycle() {
        log.info("Starting daily adaptive learning cycle...");

        List<Product> activeProducts = productRepository.findByActiveTrue();

        for (Product product : activeProducts) {
            try {
                analyzeProductPerformance(product);
                updateModelParameters(product);
                learnPatterns(product);
            } catch (Exception e) {
                log.error("Error in learning cycle for product {}: {}", product.getSku(), e.getMessage());
            }
        }

        log.info("Daily learning cycle completed for {} products", activeProducts.size());
    }

    /**
     * Analyse la performance des prédictions pour un produit
     */
    private void analyzeProductPerformance(Product product) {
        LocalDateTime weekAgo = LocalDateTime.now().minusDays(7);
        List<StockMovement> recentMovements = movementRepository.findByProductAndDateRange(
                product.getId(), weekAgo, LocalDateTime.now());

        // Calculer la demande réelle par jour
        Map<LocalDate, Integer> actualDemand = recentMovements.stream()
                .filter(m -> m.getType() == StockMovement.MovementType.OUT)
                .collect(Collectors.groupingBy(
                        m -> m.getCreatedAt().toLocalDate(),
                        Collectors.summingInt(StockMovement::getQuantity)
                ));

        // Récupérer les prédictions passées
        ModelParameters params = getModelParameters(product.getId());
        Map<LocalDate, PredictionRecord> predictions = params.getPastPredictions();

        // Calculer les métriques de précision
        AccuracyMetrics metrics = calculateAccuracy(predictions, actualDemand);
        productAccuracy.put(product.getId(), metrics);

        log.debug("Product {}: MAPE={:.2f}%, Bias={:.2f}",
                product.getSku(), metrics.getMape(), metrics.getBias());
    }

    /**
     * Calcule les métriques de précision
     */
    private AccuracyMetrics calculateAccuracy(Map<LocalDate, PredictionRecord> predictions,
                                               Map<LocalDate, Integer> actualDemand) {
        List<Double> errors = new ArrayList<>();
        List<Double> biases = new ArrayList<>();

        for (Map.Entry<LocalDate, PredictionRecord> entry : predictions.entrySet()) {
            LocalDate date = entry.getKey();
            int predicted = entry.getValue().getPredictedDemand();
            Integer actual = actualDemand.get(date);

            if (actual != null && actual > 0) {
                double error = Math.abs(predicted - actual) / (double) actual;
                double bias = (predicted - actual) / (double) actual;
                errors.add(error);
                biases.add(bias);
            }
        }

        if (errors.isEmpty()) {
            return new AccuracyMetrics(0, 0, 0, 0, 0);
        }

        double mape = errors.stream().mapToDouble(d -> d).average().orElse(0) * 100;
        double bias = biases.stream().mapToDouble(d -> d).average().orElse(0) * 100;
        double rmse = Math.sqrt(errors.stream().mapToDouble(e -> e * e).average().orElse(0)) * 100;
        double maxError = errors.stream().mapToDouble(d -> d).max().orElse(0) * 100;
        double medianError = calculateMedian(errors) * 100;

        return new AccuracyMetrics(mape, bias, rmse, maxError, medianError);
    }

    /**
     * Met à jour les paramètres du modèle en fonction des performances
     */
    private void updateModelParameters(Product product) {
        AccuracyMetrics metrics = productAccuracy.get(product.getId());
        if (metrics == null) return;

        ModelParameters params = getModelParameters(product.getId());

        // Ajuster le facteur de correction en fonction du biais
        if (Math.abs(metrics.getBias()) > 10) {
            // Si biais positif (sur-estimation), réduire les prédictions futures
            // Si biais négatif (sous-estimation), augmenter les prédictions
            double correction = 1.0 - (metrics.getBias() / 200.0);
            correction = Math.max(0.7, Math.min(1.3, correction));
            params.setBiasCorrection(correction);
            log.debug("Product {}: Adjusted bias correction to {}", product.getSku(), correction);
        }

        // Ajuster le poids des modèles selon MAPE
        if (metrics.getMape() > 30) {
            // Précision faible - donner plus de poids aux méthodes robustes
            params.setTrendWeight(0.2);
            params.setExponentialWeight(0.25);
            params.setMovingAverageWeight(0.35);
            params.setHoltsWeight(0.2);
        } else if (metrics.getMape() < 15) {
            // Bonne précision - maintenir les poids actuels
            params.setConfidenceBonus(0.1);
        }

        // Ajuster selon la variabilité des erreurs
        if (metrics.getRmse() > metrics.getMape() * 1.5) {
            // Erreurs très variables - augmenter le stock de sécurité recommandé
            params.setSafetyStockMultiplier(1.2);
        }
    }

    /**
     * Apprend les patterns de demande spécifiques au produit
     */
    private void learnPatterns(Product product) {
        LocalDateTime since = LocalDateTime.now().minusDays(90);
        List<StockMovement> movements = movementRepository.findByProductAndDateRange(
                product.getId(), since, LocalDateTime.now());

        if (movements.size() < 30) return;

        LearnedPatterns patterns = getLearnedPatterns(product.getId());

        // Apprendre les patterns hebdomadaires
        Map<Integer, List<Integer>> byDayOfWeek = new HashMap<>();
        for (StockMovement m : movements) {
            if (m.getType() == StockMovement.MovementType.OUT) {
                int day = m.getCreatedAt().getDayOfWeek().getValue();
                byDayOfWeek.computeIfAbsent(day, k -> new ArrayList<>()).add(m.getQuantity());
            }
        }

        double overallAvg = movements.stream()
                .filter(m -> m.getType() == StockMovement.MovementType.OUT)
                .mapToInt(StockMovement::getQuantity)
                .average()
                .orElse(1);

        double[] weeklyFactors = new double[7];
        for (int i = 1; i <= 7; i++) {
            List<Integer> dayQuantities = byDayOfWeek.getOrDefault(i, List.of());
            double dayAvg = dayQuantities.stream().mapToInt(q -> q).average().orElse(overallAvg);
            weeklyFactors[i - 1] = dayAvg / overallAvg;
        }
        patterns.setWeeklyFactors(weeklyFactors);

        // Apprendre les patterns mensuels (début, milieu, fin de mois)
        Map<Integer, List<Integer>> byMonthPeriod = new HashMap<>();
        for (StockMovement m : movements) {
            if (m.getType() == StockMovement.MovementType.OUT) {
                int day = m.getCreatedAt().getDayOfMonth();
                int period = day <= 10 ? 0 : (day <= 20 ? 1 : 2);
                byMonthPeriod.computeIfAbsent(period, k -> new ArrayList<>()).add(m.getQuantity());
            }
        }

        double[] monthlyFactors = new double[3];
        for (int i = 0; i < 3; i++) {
            List<Integer> periodQuantities = byMonthPeriod.getOrDefault(i, List.of());
            double periodAvg = periodQuantities.stream().mapToInt(q -> q).average().orElse(overallAvg);
            monthlyFactors[i] = periodAvg / overallAvg;
        }
        patterns.setMonthlyFactors(monthlyFactors);

        // Détecter la tendance globale
        if (movements.size() >= 60) {
            // Comparer les 30 derniers jours aux 30 jours précédents
            List<StockMovement> recent = movements.stream()
                    .filter(m -> m.getCreatedAt().isAfter(LocalDateTime.now().minusDays(30)))
                    .filter(m -> m.getType() == StockMovement.MovementType.OUT)
                    .collect(Collectors.toList());

            List<StockMovement> older = movements.stream()
                    .filter(m -> m.getCreatedAt().isBefore(LocalDateTime.now().minusDays(30)))
                    .filter(m -> m.getType() == StockMovement.MovementType.OUT)
                    .collect(Collectors.toList());

            double recentAvg = recent.stream().mapToInt(StockMovement::getQuantity).average().orElse(0);
            double olderAvg = older.stream().mapToInt(StockMovement::getQuantity).average().orElse(1);

            double trendFactor = recentAvg / (olderAvg > 0 ? olderAvg : 1);
            patterns.setTrendFactor(trendFactor);
        }

        log.debug("Product {}: Learned patterns - Weekly={}, Monthly={}, Trend={}",
                product.getSku(),
                Arrays.toString(weeklyFactors),
                Arrays.toString(monthlyFactors),
                patterns.getTrendFactor());
    }

    /**
     * Applique les ajustements appris à une prédiction de base
     */
    public double applyLearnedAdjustments(Long productId, double basePrediction, LocalDate date) {
        ModelParameters params = getModelParameters(productId);
        LearnedPatterns patterns = getLearnedPatterns(productId);

        double adjusted = basePrediction;

        // Appliquer la correction de biais
        adjusted *= params.getBiasCorrection();

        // Appliquer le facteur hebdomadaire
        int dayOfWeek = date.getDayOfWeek().getValue() - 1;
        if (patterns.getWeeklyFactors() != null && dayOfWeek < patterns.getWeeklyFactors().length) {
            adjusted *= patterns.getWeeklyFactors()[dayOfWeek];
        }

        // Appliquer le facteur mensuel
        int monthPeriod = date.getDayOfMonth() <= 10 ? 0 : (date.getDayOfMonth() <= 20 ? 1 : 2);
        if (patterns.getMonthlyFactors() != null && monthPeriod < patterns.getMonthlyFactors().length) {
            adjusted *= patterns.getMonthlyFactors()[monthPeriod];
        }

        // Appliquer la tendance (avec amortissement dans le futur)
        if (patterns.getTrendFactor() != 1.0) {
            long daysFromNow = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), date);
            double trendImpact = 1 + (patterns.getTrendFactor() - 1) * Math.exp(-daysFromNow / 30.0);
            adjusted *= trendImpact;
        }

        return adjusted;
    }

    /**
     * Calcule la confiance ajustée basée sur l'historique de précision
     */
    public double getAdjustedConfidence(Long productId, double baseConfidence) {
        AccuracyMetrics metrics = productAccuracy.get(productId);
        if (metrics == null) return baseConfidence;

        // Ajuster la confiance selon MAPE historique
        double accuracyFactor = 1.0;
        if (metrics.getMape() < 10) {
            accuracyFactor = 1.1; // Très précis
        } else if (metrics.getMape() > 30) {
            accuracyFactor = 0.8; // Peu précis
        } else if (metrics.getMape() > 50) {
            accuracyFactor = 0.6; // Très imprécis
        }

        ModelParameters params = getModelParameters(productId);
        double adjustedConfidence = baseConfidence * accuracyFactor + params.getConfidenceBonus();

        return Math.max(0.3, Math.min(0.95, adjustedConfidence));
    }

    /**
     * Obtient un résumé des performances d'apprentissage
     */
    public LearningReport generateLearningReport() {
        int totalProducts = productModels.size();
        int productsWithGoodAccuracy = 0;
        int productsNeedingAttention = 0;
        double avgMape = 0;

        for (Map.Entry<Long, AccuracyMetrics> entry : productAccuracy.entrySet()) {
            AccuracyMetrics metrics = entry.getValue();
            avgMape += metrics.getMape();

            if (metrics.getMape() < 20) {
                productsWithGoodAccuracy++;
            } else if (metrics.getMape() > 40) {
                productsNeedingAttention++;
            }
        }

        if (!productAccuracy.isEmpty()) {
            avgMape /= productAccuracy.size();
        }

        return new LearningReport(
                totalProducts,
                productsWithGoodAccuracy,
                productsNeedingAttention,
                avgMape,
                productAccuracy
        );
    }

    // Helper method
    private double calculateMedian(List<Double> values) {
        if (values.isEmpty()) return 0;
        List<Double> sorted = values.stream().sorted().collect(Collectors.toList());
        int n = sorted.size();
        return n % 2 == 0 ? (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2 : sorted.get(n / 2);
    }

    // Inner classes

    @lombok.Data
    public static class ModelParameters {
        private double biasCorrection = 1.0;
        private double trendWeight = 0.25;
        private double exponentialWeight = 0.25;
        private double movingAverageWeight = 0.25;
        private double holtsWeight = 0.25;
        private double confidenceBonus = 0.0;
        private double safetyStockMultiplier = 1.0;
        private Map<LocalDate, PredictionRecord> pastPredictions = new ConcurrentHashMap<>();

        public void addPrediction(LocalDate date, int predicted, double confidence) {
            pastPredictions.put(date, new PredictionRecord(predicted, confidence));
            // Garder seulement les 30 derniers jours
            LocalDate cutoff = LocalDate.now().minusDays(30);
            pastPredictions.entrySet().removeIf(e -> e.getKey().isBefore(cutoff));
        }
    }

    @lombok.Data
    @lombok.AllArgsConstructor
    public static class PredictionRecord {
        private int predictedDemand;
        private double confidence;
    }

    @lombok.Data
    public static class LearnedPatterns {
        private double[] weeklyFactors = new double[]{1, 1, 1, 1, 1, 1, 1};
        private double[] monthlyFactors = new double[]{1, 1, 1};
        private double trendFactor = 1.0;
        private Map<String, Double> specialDayFactors = new HashMap<>();
    }

    @lombok.Data
    @lombok.AllArgsConstructor
    public static class AccuracyMetrics {
        private double mape;       // Mean Absolute Percentage Error
        private double bias;       // Biais moyen (sur/sous-estimation)
        private double rmse;       // Root Mean Square Error
        private double maxError;   // Erreur maximale
        private double medianError; // Erreur médiane
    }

    @lombok.Data
    @lombok.AllArgsConstructor
    public static class LearningReport {
        private int totalProductsTracked;
        private int productsWithGoodAccuracy;
        private int productsNeedingAttention;
        private double averageMape;
        private Map<Long, AccuracyMetrics> productMetrics;
    }
}
