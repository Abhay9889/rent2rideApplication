package com.renteridee.repository;

import com.renteridee.entity.Booking;
import com.renteridee.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {
    Optional<Booking> findByBookingReference(String bookingReference);
    List<Booking> findByUserIdOrderByCreatedAtDesc(UUID userId);
    List<Booking> findByUserIdAndStatus(UUID userId, BookingStatus status);
    boolean existsByBookingReference(String ref);
    List<Booking> findByVehicleIdInOrderByCreatedAtDesc(List<UUID> vehicleIds);

    /**
     * Bookings that hold a unit of the vehicle inside the requested window
     * (standard interval-overlap predicate on dates). Used to enforce stock.
     */
    @Query("SELECT COUNT(b) FROM Booking b WHERE b.vehicle.id = :vehicleId "
            + "AND b.status IN :statuses "
            + "AND b.startDate < :endDate AND b.endDate > :startDate")
    long countOverlappingBookings(@Param("vehicleId") UUID vehicleId,
                                  @Param("statuses") Collection<BookingStatus> statuses,
                                  @Param("startDate") LocalDate startDate,
                                  @Param("endDate") LocalDate endDate);
}
