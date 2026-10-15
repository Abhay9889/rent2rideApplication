package com.renteridee.repository;

import com.renteridee.entity.VehicleBlackout;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface VehicleBlackoutRepository extends JpaRepository<VehicleBlackout, UUID> {

    List<VehicleBlackout> findByVehicleIdOrderByStartsAtDesc(UUID vehicleId);

    /**
     * All future windows for a vehicle — a booking is rejected when it
     * overlaps any of these ranges (standard interval-overlap predicate).
     */
    List<VehicleBlackout> findByVehicleIdAndEndsAtAfter(UUID vehicleId, LocalDateTime now);
}
