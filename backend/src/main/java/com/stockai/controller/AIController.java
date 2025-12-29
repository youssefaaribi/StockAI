package com.stockai.controller;

import com.stockai.ai.AnomalyDetector;
import com.stockai.ai.StockOptimizer;
import com.stockai.dto.PredictionResult;
import com.stockai.service.AIService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AIController {

    private final AIService aiService;

    // Predictions
    @GetMapping("/predictions/{productId}")
    public ResponseEntity<PredictionResult> getPrediction(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(aiService.getPrediction(productId, days));
    }

    @GetMapping("/predictions")
    public ResponseEntity<List<PredictionResult>> getAllPredictions(
            @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(aiService.getAllPredictions(days));
    }

    @GetMapping("/predictions/critical")
    public ResponseEntity<List<PredictionResult>> getCriticalPredictions(
            @RequestParam(defaultValue = "14") int days) {
        return ResponseEntity.ok(aiService.getCriticalPredictions(days));
    }

    // Anomaly Detection
    @GetMapping("/anomalies/{productId}")
    public ResponseEntity<List<AnomalyDetector.AnomalyResult>> detectAnomalies(
            @PathVariable Long productId) {
        return ResponseEntity.ok(aiService.detectAnomalies(productId));
    }

    @GetMapping("/anomalies")
    public ResponseEntity<List<AnomalyDetector.AnomalyResult>> detectAllAnomalies() {
        return ResponseEntity.ok(aiService.detectAllAnomalies());
    }

    // Optimization
    @GetMapping("/optimize/{productId}")
    public ResponseEntity<StockOptimizer.OptimizationResult> optimizeProduct(
            @PathVariable Long productId) {
        return ResponseEntity.ok(aiService.optimizeProduct(productId));
    }

    @GetMapping("/optimize")
    public ResponseEntity<List<StockOptimizer.OptimizationResult>> optimizeAll() {
        return ResponseEntity.ok(aiService.optimizeAllProducts());
    }

    // Reorder Suggestions
    @GetMapping("/reorder-suggestions")
    public ResponseEntity<List<StockOptimizer.ReorderSuggestion>> getReorderSuggestions() {
        return ResponseEntity.ok(aiService.getReorderSuggestions());
    }
}
