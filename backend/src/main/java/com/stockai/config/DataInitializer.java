package com.stockai.config;

import com.stockai.entity.*;
import com.stockai.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            initializeData();
        }
    }

    private void initializeData() {
        log.info("Initializing demo data...");

        // Create Users
        User admin = User.builder()
                .email("admin@stockai.com")
                .password(passwordEncoder.encode("admin123"))
                .firstName("Admin")
                .lastName("System")
                .role(User.Role.ADMIN)
                .active(true)
                .build();

        User manager = User.builder()
                .email("manager@stockai.com")
                .password(passwordEncoder.encode("manager123"))
                .firstName("Jean")
                .lastName("Dupont")
                .role(User.Role.MANAGER)
                .active(true)
                .build();

        User user = User.builder()
                .email("user@stockai.com")
                .password(passwordEncoder.encode("user123"))
                .firstName("Marie")
                .lastName("Martin")
                .role(User.Role.USER)
                .active(true)
                .build();

        userRepository.saveAll(Arrays.asList(admin, manager, user));

        // Create Categories
        List<Category> categories = Arrays.asList(
                Category.builder().name("Electronique").description("Produits electroniques").color("#3B82F6").build(),
                Category.builder().name("Bureautique").description("Fournitures de bureau").color("#10B981").build(),
                Category.builder().name("Informatique").description("Materiel informatique").color("#8B5CF6").build(),
                Category.builder().name("Mobilier").description("Meubles et accessoires").color("#F59E0B").build(),
                Category.builder().name("Consommables").description("Produits consommables").color("#EF4444").build()
        );
        categoryRepository.saveAll(categories);

        // Create Suppliers
        List<Supplier> suppliers = Arrays.asList(
                Supplier.builder()
                        .name("TechSupply Pro")
                        .contactName("Pierre Leroy")
                        .email("contact@techsupply.com")
                        .phone("+33 1 23 45 67 89")
                        .address("123 Rue de la Tech")
                        .city("Paris")
                        .country("France")
                        .deliveryDays(3)
                        .rating(4.8)
                        .active(true)
                        .build(),
                Supplier.builder()
                        .name("Office Solutions")
                        .contactName("Sophie Bernard")
                        .email("info@officesolutions.fr")
                        .phone("+33 1 98 76 54 32")
                        .address("45 Avenue des Bureaux")
                        .city("Lyon")
                        .country("France")
                        .deliveryDays(5)
                        .rating(4.5)
                        .active(true)
                        .build(),
                Supplier.builder()
                        .name("Global Electronics")
                        .contactName("Marc Dubois")
                        .email("sales@globalelec.com")
                        .phone("+33 4 56 78 90 12")
                        .address("78 Boulevard International")
                        .city("Marseille")
                        .country("France")
                        .deliveryDays(7)
                        .rating(4.2)
                        .active(true)
                        .build()
        );
        supplierRepository.saveAll(suppliers);

        // Create Products
        Random random = new Random();
        List<Product> products = Arrays.asList(
                // Electronics
                createProduct("ELEC-001", "Ecran LED 27 pouces", categories.get(0), suppliers.get(0),
                        new BigDecimal("299.99"), new BigDecimal("189.99"), 45, 10, 100, 20, 30),
                createProduct("ELEC-002", "Clavier sans fil", categories.get(0), suppliers.get(0),
                        new BigDecimal("49.99"), new BigDecimal("24.99"), 120, 20, 200, 40, 50),
                createProduct("ELEC-003", "Souris ergonomique", categories.get(0), suppliers.get(0),
                        new BigDecimal("39.99"), new BigDecimal("19.99"), 85, 15, 150, 30, 40),
                createProduct("ELEC-004", "Webcam HD 1080p", categories.get(0), suppliers.get(2),
                        new BigDecimal("79.99"), new BigDecimal("45.99"), 8, 10, 80, 15, 25),
                createProduct("ELEC-005", "Casque audio Bluetooth", categories.get(0), suppliers.get(2),
                        new BigDecimal("129.99"), new BigDecimal("69.99"), 32, 10, 60, 15, 20),

                // Office supplies
                createProduct("BUREAU-001", "Ramette papier A4 (500 feuilles)", categories.get(1), suppliers.get(1),
                        new BigDecimal("5.99"), new BigDecimal("2.99"), 500, 100, 1000, 200, 300),
                createProduct("BUREAU-002", "Stylos bille (pack 50)", categories.get(1), suppliers.get(1),
                        new BigDecimal("12.99"), new BigDecimal("6.99"), 75, 20, 200, 40, 50),
                createProduct("BUREAU-003", "Classeurs A4 (lot de 10)", categories.get(1), suppliers.get(1),
                        new BigDecimal("24.99"), new BigDecimal("14.99"), 3, 10, 100, 20, 30),
                createProduct("BUREAU-004", "Agrafeuse professionnelle", categories.get(1), suppliers.get(1),
                        new BigDecimal("19.99"), new BigDecimal("9.99"), 28, 5, 50, 10, 15),

                // IT
                createProduct("INFO-001", "Ordinateur portable 15 pouces", categories.get(2), suppliers.get(0),
                        new BigDecimal("899.99"), new BigDecimal("649.99"), 15, 5, 30, 8, 10),
                createProduct("INFO-002", "Disque SSD 1To", categories.get(2), suppliers.get(2),
                        new BigDecimal("89.99"), new BigDecimal("54.99"), 42, 10, 80, 20, 25),
                createProduct("INFO-003", "Cle USB 64Go", categories.get(2), suppliers.get(2),
                        new BigDecimal("14.99"), new BigDecimal("7.99"), 0, 20, 200, 50, 60),
                createProduct("INFO-004", "Cable HDMI 2m", categories.get(2), suppliers.get(0),
                        new BigDecimal("9.99"), new BigDecimal("4.99"), 95, 30, 200, 50, 60),

                // Furniture
                createProduct("MOBIL-001", "Chaise de bureau ergonomique", categories.get(3), suppliers.get(1),
                        new BigDecimal("249.99"), new BigDecimal("149.99"), 12, 3, 20, 5, 8),
                createProduct("MOBIL-002", "Bureau ajustable", categories.get(3), suppliers.get(1),
                        new BigDecimal("399.99"), new BigDecimal("249.99"), 6, 2, 15, 4, 5),

                // Consumables
                createProduct("CONS-001", "Cartouche encre noire", categories.get(4), suppliers.get(1),
                        new BigDecimal("29.99"), new BigDecimal("14.99"), 55, 20, 100, 30, 40),
                createProduct("CONS-002", "Cartouche encre couleur", categories.get(4), suppliers.get(1),
                        new BigDecimal("39.99"), new BigDecimal("19.99"), 38, 15, 80, 25, 35),
                createProduct("CONS-003", "Toner laser", categories.get(4), suppliers.get(2),
                        new BigDecimal("79.99"), new BigDecimal("44.99"), 18, 5, 40, 10, 15)
        );
        productRepository.saveAll(products);

        // Create some stock movements for history
        for (Product product : products) {
            int numMovements = random.nextInt(10) + 5;
            for (int i = 0; i < numMovements; i++) {
                StockMovement.MovementType type = random.nextBoolean()
                        ? StockMovement.MovementType.IN
                        : StockMovement.MovementType.OUT;
                int quantity = random.nextInt(20) + 1;

                StockMovement movement = StockMovement.builder()
                        .product(product)
                        .type(type)
                        .quantity(quantity)
                        .previousStock(product.getCurrentStock())
                        .newStock(type == StockMovement.MovementType.IN
                                ? product.getCurrentStock() + quantity
                                : Math.max(0, product.getCurrentStock() - quantity))
                        .reference("INIT-" + System.currentTimeMillis())
                        .notes("Mouvement initial de demonstration")
                        .createdBy(admin)
                        .build();

                movementRepository.save(movement);
            }
        }

        log.info("Demo data initialized successfully!");
        log.info("Admin login: admin@stockai.com / admin123");
        log.info("Manager login: manager@stockai.com / manager123");
        log.info("User login: user@stockai.com / user123");
    }

    private Product createProduct(String sku, String name, Category category, Supplier supplier,
                                   BigDecimal unitPrice, BigDecimal costPrice, int currentStock,
                                   int minStock, int maxStock, int reorderPoint, int reorderQuantity) {
        return Product.builder()
                .sku(sku)
                .name(name)
                .description("Description pour " + name)
                .category(category)
                .supplier(supplier)
                .unitPrice(unitPrice)
                .costPrice(costPrice)
                .currentStock(currentStock)
                .minStock(minStock)
                .maxStock(maxStock)
                .reorderPoint(reorderPoint)
                .reorderQuantity(reorderQuantity)
                .unit("unite")
                .active(true)
                .build();
    }
}
