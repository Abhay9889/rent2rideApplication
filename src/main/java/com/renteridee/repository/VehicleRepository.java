package com.renteridee.repository;

import com.renteridee.entity.Vehicle;
import com.renteridee.enums.VehicleCategory;
import com.renteridee.enums.VehicleType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, UUID>, JpaSpecificationExecutor<Vehicle> {
    List<Vehicle> findByType(VehicleType type);
    List<Vehicle> findByBrandId(String brandId);
    List<Vehicle> findByCategory(VehicleCategory category);
    List<Vehicle> findByTypeAndIsAvailableTrue(VehicleType type);
    List<Vehicle> findByBrandIdAndIsAvailableTrue(String brandId);
    List<Vehicle> findByOwnerEmailIgnoreCase(String ownerEmail);

    @Query("SELECT v FROM Vehicle v WHERE v.isAvailable = true AND (LOWER(v.model) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(v.brand.name) LIKE LOWER(CONCAT('%', :search, '%')))")
    List<Vehicle> searchAvailableVehicles(@Param("search") String search);
}
