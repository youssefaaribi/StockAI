package com.stockai.service;

import com.stockai.ai.AnomalyDetector;
import com.stockai.ai.DemandPredictor;
import com.stockai.ai.StockOptimizer;
import com.stockai.dto.PredictionResult;
import com.stockai.entity.Product;
import com.stockai.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AIService {

    private final DemandPredictor demandPredictor;
    private final AnomalyDetector anomalyDetector;
    private final StockOptimizer stockOptimizer;
    private final ProductRepository productRepository;

    public PredictionResult getPrediction(Long productId, int forecastDays) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        return demandPredictor.predict(product, forecastDays);
    }

    public List<PredictionResult> getAllPredictions(int forecastDays) {
        return productRepository.findByActiveTrue().stream()
                .map(product -> demandPredictor.predict(product, forecastDays))
                .collect(Collectors.toList());
    }

    public List<PredictionResult> getCriticalPredictions(int forecastDays) {
        return getAllPredictions(forecastDays).stream()
                .filter(p -> "CRITICAL".equals(p.getRiskLevel()) || "HIGH".equals(p.getRiskLevel()))
                .collect(Collectors.toList());
    }

    public List<AnomalyDetector.AnomalyResult> detectAnomalies(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        return anomalyDetector.detectAnomalies(product, 30);
    }

    public List<AnomalyDetector.AnomalyResult> detectAllAnomalies() {
        List<AnomalyDetector.AnomalyResult> allAnomalies = new ArrayList<>();
        for (Product product : productRepository.findByActiveTrue()) {
            allAnomalies.addAll(anomalyDetector.detectAnomalies(product, 30));
        }
        return allAnomalies;
    }

    public StockOptimizer.OptimizationResult optimizeProduct(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        return stockOptimizer.optimizeStock(product);
    }

    public List<StockOptimizer.OptimizationResult> optimizeAllProducts() {
        return productRepository.findByActiveTrue().stream()
                .map(stockOptimizer::optimizeStock)
                .collect(Collectors.toList());
    }

    public List<StockOptimizer.ReorderSuggestion> getReorderSuggestions() {
        return stockOptimizer.generateReorderSuggestions();
    }

    // Scheduled tasks for automatic analysis
    @Scheduled(cron = "0 0 6 * * *") // Every day at 6 AM
    public void dailyStockAnalysis() {
        log.info("Running daily stock analysis...");

        // Check for anomalies
        List<AnomalyDetector.AnomalyResult> anomalies = detectAllAnomalies();
        log.info("Found {} anomalies", anomalies.size());

        // Check demand spikes
        for (Product product : productRepository.findByActiveTrue()) {
            anomalyDetector.detectDemandSpike(product);
        }

        // Generate predictions for critical products
        List<PredictionResult> critical = getCriticalPredictions(14);
        log.info("Found {} critical products", critical.size());
    }

    @Scheduled(cron = "0 0 0 * * MON") // Every Monday at midnight
    public void weeklyOptimizationReport() {
        log.info("Generating weekly optimization report...");
        List<StockOptimizer.OptimizationResult> optimizations = optimizeAllProducts();

        double totalSavings = optimizations.stream()
                .mapToDouble(o -> o.getPotentialSavings().doubleValue())
                .sum();

        log.info("Total potential monthly savings: ${}", String.format("%.2f", totalSavings));
    }
}
