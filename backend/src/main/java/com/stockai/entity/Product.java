package com.stockai.entity;

import jakarta.persistence.*;
import lombok.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "products")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String sku;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false)
    private BigDecimal unitPrice;

    private BigDecimal costPrice;

    @Column(nullable = false)
    private Integer currentStock;

    private Integer minStock;

    private Integer maxStock;

    private Integer reorderPoint;

    private Integer reorderQuantity;

    private String unit;

    private String imageUrl;

    private String barcode;

    private boolean active = true;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL)
    @JsonIgnore
    @Builder.Default
    private List<StockMovement> movements = new ArrayList<>();

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    @Transient
    public String getStockStatus() {
        if (currentStock <= 0) return "OUT_OF_STOCK";
        if (minStock != null && currentStock <= minStock) return "LOW_STOCK";
        if (reorderPoint != null && currentStock <= reorderPoint) return "REORDER";
        return "IN_STOCK";
    }

    @Transient
    public BigDecimal getStockValue() {
        if (costPrice != null && currentStock != null) {
            return costPrice.multiply(BigDecimal.valueOf(currentStock));
        }
        return BigDecimal.ZERO;
    }
}
