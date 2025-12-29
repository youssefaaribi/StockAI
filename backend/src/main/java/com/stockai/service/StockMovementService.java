package com.stockai.service;

import com.stockai.dto.StockMovementDTO;
import com.stockai.entity.Product;
import com.stockai.entity.StockMovement;
import com.stockai.entity.User;
import com.stockai.repository.ProductRepository;
import com.stockai.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StockMovementService {

    private final StockMovementRepository movementRepository;
    private final ProductRepository productRepository;
    private final AlertService alertService;

    public List<StockMovement> findAll() {
        return movementRepository.findAll();
    }

    public List<StockMovement> findByProduct(Long productId) {
        return movementRepository.findByProductIdOrderByCreatedAtDesc(productId);
    }

    public List<StockMovement> findByDateRange(LocalDateTime start, LocalDateTime end) {
        return movementRepository.findByDateRange(start, end);
    }

    @Transactional
    public StockMovement createMovement(StockMovementDTO dto, User user) {
        Product product = productRepository.findById(dto.getProductId())
                .orElseThrow(() -> new RuntimeException("Product not found"));

        int previousStock = product.getCurrentStock();
        int newStock = calculateNewStock(previousStock, dto.getType(), dto.getQuantity());

        if (newStock < 0) {
            throw new RuntimeException("Insufficient stock. Available: " + previousStock);
        }

        product.setCurrentStock(newStock);
        productRepository.save(product);

        StockMovement movement = StockMovement.builder()
                .product(product)
                .type(dto.getType())
                .quantity(dto.getQuantity())
                .previousStock(previousStock)
                .newStock(newStock)
                .reference(dto.getReference())
                .notes(dto.getNotes())
                .createdBy(user)
                .build();

        StockMovement saved = movementRepository.save(movement);

        // Check for alerts after movement
        alertService.checkStockAlerts(product);

        return saved;
    }

    private int calculateNewStock(int currentStock, StockMovement.MovementType type, int quantity) {
        return switch (type) {
            case IN, RETURN -> currentStock + quantity;
            case OUT, DAMAGE, EXPIRED -> currentStock - quantity;
            case ADJUSTMENT -> quantity; // Direct set
            case TRANSFER -> currentStock; // No change for this location
        };
    }

    public Long countMovementsToday() {
        LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        return movementRepository.countMovementsSince(startOfDay);
    }

    public List<Object[]> getMovementsByType(LocalDateTime since) {
        return movementRepository.countMovementsByTypeSince(since);
    }

    public List<Object[]> getProductMovementSummary(Long productId, LocalDateTime start, LocalDateTime end) {
        return movementRepository.getMovementSummaryByProduct(productId, start, end);
    }
}
