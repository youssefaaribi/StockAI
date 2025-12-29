package com.stockai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PredictionResult {
    private Long productId;
    private String productName;
    private String sku;
    private Integer currentStock;
    private List<DailyPrediction> predictions;
    private Integer daysUntilStockout;
    private LocalDate stockoutDate;
    private Integer recommendedReorderQuantity;
    private LocalDate suggestedReorderDate;
    private Double averageDailyDemand;
    private Double confidence;
    private String riskLevel;
    private List<String> recommendations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyPrediction {
        private LocalDate date;
        private Integer predictedDemand;
        private Integer predictedStock;
        private Double confidenceLow;
        private Double confidenceHigh;
    }
}
