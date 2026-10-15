package com.renteridee.repository;

import com.renteridee.entity.Booking;
import com.renteridee.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {
    Optional<Booking> findByBookingReference(String bookingReference);
    List<Booking> findByUserIdOrderByCreatedAtDesc(UUID userId);
    List<Booking> findByUserIdAndStatus(UUID userId, BookingStatus status);
    boolean existsByBookingReference(String ref);
    List<Booking> findByVehicleIdInOrderByCreatedAtDesc(List<UUID> vehicleIds);
}
