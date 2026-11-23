package com.renteridee.repository;

import com.renteridee.entity.Brand;
import com.renteridee.enums.VehicleType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BrandRepository extends JpaRepository<Brand, String> {
    List<Brand> findByType(VehicleType type);
    Optional<Brand> findByName(String name);
    Optional<Brand> findByNameIgnoreCase(String name);
}
