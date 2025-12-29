package com.stockai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class ProductDTO {
    private Long id;

    @NotBlank(message = "SKU is required")
    private String sku;

    @NotBlank(message = "Name is required")
    private String name;

    private String description;

    @NotNull(message = "Unit price is required")
    @Positive(message = "Unit price must be positive")
    private BigDecimal unitPrice;

    private BigDecimal costPrice;

    @NotNull(message = "Current stock is required")
    private Integer currentStock;

    private Integer minStock;
    private Integer maxStock;
    private Integer reorderPoint;
    private Integer reorderQuantity;
    private String unit;
    private String imageUrl;
    private String barcode;
    private Long categoryId;
    private Long supplierId;
    private boolean active = true;
}
