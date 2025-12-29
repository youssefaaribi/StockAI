package com.stockai.service;

import com.stockai.dto.ProductDTO;
import com.stockai.entity.Category;
import com.stockai.entity.Product;
import com.stockai.entity.Supplier;
import com.stockai.repository.CategoryRepository;
import com.stockai.repository.ProductRepository;
import com.stockai.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;

    public List<Product> findAll() {
        return productRepository.findAll();
    }

    public List<Product> findActive() {
        return productRepository.findByActiveTrue();
    }

    public Optional<Product> findById(Long id) {
        return productRepository.findById(id);
    }

    public Optional<Product> findBySku(String sku) {
        return productRepository.findBySku(sku);
    }

    public List<Product> findByCategory(Long categoryId) {
        return productRepository.findByCategoryId(categoryId);
    }

    public List<Product> findBySupplier(Long supplierId) {
        return productRepository.findBySupplierId(supplierId);
    }

    public List<Product> search(String query) {
        return productRepository.findByNameContainingIgnoreCase(query);
    }

    public List<Product> findLowStock() {
        return productRepository.findLowStockProducts();
    }

    public List<Product> findOutOfStock() {
        return productRepository.findOutOfStockProducts();
    }

    public List<Product> findNeedingReorder() {
        return productRepository.findProductsNeedingReorder();
    }

    @Transactional
    public Product create(ProductDTO dto) {
        if (productRepository.existsBySku(dto.getSku())) {
            throw new RuntimeException("SKU already exists: " + dto.getSku());
        }

        Product product = Product.builder()
                .sku(dto.getSku())
                .name(dto.getName())
                .description(dto.getDescription())
                .unitPrice(dto.getUnitPrice())
                .costPrice(dto.getCostPrice())
                .currentStock(dto.getCurrentStock())
                .minStock(dto.getMinStock())
                .maxStock(dto.getMaxStock())
                .reorderPoint(dto.getReorderPoint())
                .reorderQuantity(dto.getReorderQuantity())
                .unit(dto.getUnit())
                .imageUrl(dto.getImageUrl())
                .barcode(dto.getBarcode())
                .active(dto.isActive())
                .build();

        if (dto.getCategoryId() != null) {
            Category category = categoryRepository.findById(dto.getCategoryId())
                    .orElseThrow(() -> new RuntimeException("Category not found"));
            product.setCategory(category);
        }

        if (dto.getSupplierId() != null) {
            Supplier supplier = supplierRepository.findById(dto.getSupplierId())
                    .orElseThrow(() -> new RuntimeException("Supplier not found"));
            product.setSupplier(supplier);
        }

        return productRepository.save(product);
    }

    @Transactional
    public Product update(Long id, ProductDTO dto) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        product.setName(dto.getName());
        product.setDescription(dto.getDescription());
        product.setUnitPrice(dto.getUnitPrice());
        product.setCostPrice(dto.getCostPrice());
        product.setMinStock(dto.getMinStock());
        product.setMaxStock(dto.getMaxStock());
        product.setReorderPoint(dto.getReorderPoint());
        product.setReorderQuantity(dto.getReorderQuantity());
        product.setUnit(dto.getUnit());
        product.setImageUrl(dto.getImageUrl());
        product.setBarcode(dto.getBarcode());
        product.setActive(dto.isActive());

        if (dto.getCategoryId() != null) {
            Category category = categoryRepository.findById(dto.getCategoryId())
                    .orElseThrow(() -> new RuntimeException("Category not found"));
            product.setCategory(category);
        }

        if (dto.getSupplierId() != null) {
            Supplier supplier = supplierRepository.findById(dto.getSupplierId())
                    .orElseThrow(() -> new RuntimeException("Supplier not found"));
            product.setSupplier(supplier);
        }

        return productRepository.save(product);
    }

    @Transactional
    public void delete(Long id) {
        productRepository.deleteById(id);
    }

    @Transactional
    public void toggleActive(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        product.setActive(!product.isActive());
        productRepository.save(product);
    }

    public Double getTotalStockValue() {
        Double value = productRepository.getTotalStockValue();
        return value != null ? value : 0.0;
    }

    public Long countLowStock() {
        return productRepository.countLowStockProducts();
    }

    public Long countOutOfStock() {
        return productRepository.countOutOfStockProducts();
    }
}
