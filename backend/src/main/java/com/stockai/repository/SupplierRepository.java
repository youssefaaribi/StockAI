package com.stockai.repository;

import com.stockai.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.List;

@Repository
public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    Optional<Supplier> findByEmail(String email);
    List<Supplier> findByActiveTrue();
    List<Supplier> findByCity(String city);
    List<Supplier> findByCountry(String country);
    List<Supplier> findByRatingGreaterThanEqual(Double rating);
}
