package com.stockai.controller;

import com.stockai.dto.StockMovementDTO;
import com.stockai.entity.StockMovement;
import com.stockai.entity.User;
import com.stockai.service.AuthService;
import com.stockai.service.StockMovementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/movements")
@RequiredArgsConstructor
public class StockMovementController {

    private final StockMovementService movementService;
    private final AuthService authService;

    @GetMapping
    public ResponseEntity<List<StockMovement>> getAll() {
        return ResponseEntity.ok(movementService.findAll());
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<List<StockMovement>> getByProduct(@PathVariable Long productId) {
        return ResponseEntity.ok(movementService.findByProduct(productId));
    }

    @GetMapping("/date-range")
    public ResponseEntity<List<StockMovement>> getByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        return ResponseEntity.ok(movementService.findByDateRange(start, end));
    }

    @PostMapping
    public ResponseEntity<StockMovement> create(
            @Valid @RequestBody StockMovementDTO dto,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = authService.getCurrentUser(userDetails.getUsername());
        return ResponseEntity.ok(movementService.createMovement(dto, user));
    }

    @PostMapping("/in")
    public ResponseEntity<StockMovement> stockIn(
            @RequestParam Long productId,
            @RequestParam Integer quantity,
            @RequestParam(required = false) String reference,
            @RequestParam(required = false) String notes,
            @AuthenticationPrincipal UserDetails userDetails) {
        StockMovementDTO dto = new StockMovementDTO();
        dto.setProductId(productId);
        dto.setType(StockMovement.MovementType.IN);
        dto.setQuantity(quantity);
        dto.setReference(reference);
        dto.setNotes(notes);

        User user = authService.getCurrentUser(userDetails.getUsername());
        return ResponseEntity.ok(movementService.createMovement(dto, user));
    }

    @PostMapping("/out")
    public ResponseEntity<StockMovement> stockOut(
            @RequestParam Long productId,
            @RequestParam Integer quantity,
            @RequestParam(required = false) String reference,
            @RequestParam(required = false) String notes,
            @AuthenticationPrincipal UserDetails userDetails) {
        StockMovementDTO dto = new StockMovementDTO();
        dto.setProductId(productId);
        dto.setType(StockMovement.MovementType.OUT);
        dto.setQuantity(quantity);
        dto.setReference(reference);
        dto.setNotes(notes);

        User user = authService.getCurrentUser(userDetails.getUsername());
        return ResponseEntity.ok(movementService.createMovement(dto, user));
    }
}
