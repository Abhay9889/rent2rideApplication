package com.renteridee.service;

import com.renteridee.dto.booking.*;
import com.renteridee.entity.Booking;
import com.renteridee.entity.User;
import com.renteridee.entity.Vehicle;
import com.renteridee.entity.VehicleBlackout;
import com.renteridee.enums.BookingStatus;
import com.renteridee.enums.DeliveryMode;
import com.renteridee.enums.VehicleCategory;
import com.renteridee.enums.VehicleType;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.BookingRepository;
import com.renteridee.repository.UserRepository;
import com.renteridee.repository.VehicleBlackoutRepository;
import com.renteridee.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Duration;

@Service
@RequiredArgsConstructor
@Transactional
public class BookingService {

    private final BookingRepository bookingRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final OfferService offerService;
    private final VehicleBlackoutRepository vehicleBlackoutRepository;
    private final StringRedisTemplate redisTemplate;

    private BigDecimal getEffectiveHourlyRate(Vehicle vehicle) {
        if (vehicle.getPricePerHour() != null && vehicle.getPricePerHour().compareTo(BigDecimal.ZERO) > 0) {
            return vehicle.getPricePerHour();
        }
        if (vehicle.getType() == VehicleType.CAR) {
            return new BigDecimal("380.00");
        }
        if (vehicle.getCategory() == VehicleCategory.SCOOTER) {
            return new BigDecimal("90.00");
        }
        return new BigDecimal("130.00");
    }

    /**
     * Rejects bookings for vehicles the owner marked unavailable / out of stock,
     * whose requested window overlaps an owner-defined unavailability window,
     * or where every unit is already held by an overlapping booking.
     */
    private void validateVehicleBookable(Vehicle vehicle, LocalDate startDate, LocalDate endDate, boolean isHourly) {
        if (Boolean.FALSE.equals(vehicle.getIsAvailable())) {
            throw new IllegalArgumentException(
                    vehicle.getModel() + " is currently marked unavailable by the owner. Please pick another ride.");
        }
        int stock = vehicle.getStockCount() != null ? vehicle.getStockCount() : 1;
        if (stock <= 0) {
            throw new IllegalArgumentException(vehicle.getModel() + " is out of stock right now.");
        }

        // Stock gate: unpaid/confirmed/active bookings each hold one unit for their
        // whole date window (day granularity, matching the DATE booking columns).
        LocalDate stockWindowStart = startDate != null ? startDate : LocalDate.now();
        LocalDate stockWindowEnd = !isHourly && endDate != null && endDate.isAfter(stockWindowStart)
                ? endDate
                : stockWindowStart.plusDays(1);
        long heldUnits = bookingRepository.countOverlappingBookings(
                vehicle.getId(),
                List.of(BookingStatus.PENDING_PAYMENT, BookingStatus.CONFIRMED, BookingStatus.ACTIVE),
                stockWindowStart, stockWindowEnd);
        if (heldUnits >= stock) {
            throw new IllegalArgumentException(
                    vehicle.getModel() + " is fully booked for the selected dates. Please choose different dates or another ride.");
        }

        LocalDateTime windowStart = startDate != null ? startDate.atStartOfDay() : LocalDate.now().atStartOfDay();
        LocalDateTime windowEnd = isHourly
                ? windowStart.plusDays(1)
                : (endDate != null ? endDate.atStartOfDay() : windowStart.plusDays(1));
        if (!isHourly && endDate != null && endDate.isAfter(startDate)) {
            windowEnd = endDate.atStartOfDay();
        }

        List<VehicleBlackout> blackouts =
                vehicleBlackoutRepository.findByVehicleIdAndEndsAtAfter(vehicle.getId(), LocalDateTime.now());
        for (VehicleBlackout blackout : blackouts) {
            boolean overlaps = blackout.getStartsAt().isBefore(windowEnd)
                    && blackout.getEndsAt().isAfter(windowStart);
            if (overlaps) {
                String reason = blackout.getReason() != null && !blackout.getReason().isBlank()
                        ? " (" + blackout.getReason() + ")" : "";
                throw new IllegalArgumentException(
                        vehicle.getModel() + " is unavailable between "
                                + blackout.getStartsAt().toLocalDate() + " and "
                                + blackout.getEndsAt().toLocalDate() + reason
                                + ". Please choose different dates or another ride.");
            }
        }
    }

    public QuoteResponse calculateQuote(QuoteRequest req) {
        Vehicle vehicle = vehicleRepository.findById(req.vehicleId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        
        boolean isHourly = "HOURLY".equalsIgnoreCase(req.rentalType()) && req.durationHours() != null && req.durationHours() > 0;

        // Availability gate: owner-flagged unavailable / out-of-stock vehicles cannot be booked
        validateVehicleBookable(vehicle, req.startDate(), req.endDate(), isHourly);

        if (!isHourly && !req.endDate().isAfter(req.startDate())) {
            throw new IllegalArgumentException("Return date must be after pickup date for a daily rental");
        }
        
        BigDecimal baseTariff;
        BigDecimal helmetRsaFee;
        int durationUnits;
        
        if (isHourly) {
            durationUnits = req.durationHours();
            BigDecimal hourlyRate = getEffectiveHourlyRate(vehicle);
            baseTariff = hourlyRate.multiply(new BigDecimal(durationUnits));
            helmetRsaFee = new BigDecimal("49.00");
        } else {
            long durationDaysLong = ChronoUnit.DAYS.between(req.startDate(), req.endDate());
            if (durationDaysLong <= 0) {
                durationDaysLong = 1;
            }
            durationUnits = (int) durationDaysLong;
            baseTariff = vehicle.getPricePerDay().multiply(new BigDecimal(durationUnits));
            helmetRsaFee = new BigDecimal("149.00");
        }
        
        BigDecimal discountAmount = BigDecimal.ZERO;
        String couponApplied = null;
        if (req.couponCode() != null && !req.couponCode().isBlank()) {
            discountAmount = offerService.calculateDiscount(req.couponCode(), baseTariff, durationUnits, vehicle.getType());
            if (discountAmount.compareTo(BigDecimal.ZERO) > 0) {
                couponApplied = req.couponCode();
            }
        }
        
        BigDecimal taxable = baseTariff.add(helmetRsaFee).subtract(discountAmount);
        if (taxable.compareTo(BigDecimal.ZERO) < 0) taxable = BigDecimal.ZERO;
        
        BigDecimal gstAmount = taxable.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = taxable.add(gstAmount).setScale(2, RoundingMode.HALF_UP);
        
        return new QuoteResponse(
            vehicle.getModel(),
            vehicle.getBrand() != null ? vehicle.getBrand().getName() : "Unknown",
            durationUnits,
            baseTariff,
            helmetRsaFee,
            discountAmount,
            couponApplied,
            gstAmount,
            totalAmount,
            isHourly ? (durationUnits + " Hours Hourly Rental") : (durationUnits + " Days Rental")
        );
    }
    
    public BookingResponse createBooking(UUID userId, CreateBookingRequest req) {
        return createBooking(userId, req, req.idempotencyKey());
    }

    public BookingResponse createBooking(UUID userId, CreateBookingRequest req, String idempotencyKey) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            try {
                String existingBookingId = redisTemplate.opsForValue().get("idempotency:booking:" + idempotencyKey);
                if (existingBookingId != null) {
                    return getBooking(UUID.fromString(existingBookingId));
                }
            } catch (Exception ignored) {
            }
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
                
        Vehicle vehicle = null;
        if (req.vehicleId() != null) {
            vehicle = vehicleRepository.findById(req.vehicleId()).orElse(null);
        }
        if (vehicle == null) {
            vehicle = vehicleRepository.findAll().stream().findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        }
        
        boolean isHourly = "HOURLY".equalsIgnoreCase(req.rentalType()) && req.durationHours() != null && req.durationHours() > 0;

        // Availability gate: owner-flagged unavailable / out-of-stock / blacked-out
        // vehicles cannot be booked through this path either.
        validateVehicleBookable(vehicle, req.startDate(), req.endDate(), isHourly);

        BigDecimal baseTariff;
        BigDecimal helmetRsaFee;
        int durationDays;
        Integer durationHours = null;
        
        if (isHourly) {
            durationHours = req.durationHours();
            durationDays = (int) Math.ceil((double) durationHours / 24.0);
            if (durationDays < 1) durationDays = 1;
            BigDecimal hourlyRate = getEffectiveHourlyRate(vehicle);
            baseTariff = hourlyRate.multiply(new BigDecimal(durationHours));
            helmetRsaFee = new BigDecimal("49.00");
        } else {
            long daysBetween = ChronoUnit.DAYS.between(req.startDate(), req.endDate());
            durationDays = daysBetween <= 0 ? 1 : (int) daysBetween;
            baseTariff = vehicle.getPricePerDay().multiply(new BigDecimal(durationDays));
            helmetRsaFee = new BigDecimal("149.00");
        }
        
        BigDecimal discountAmount = offerService.applyDiscount(req.couponCode(), baseTariff, durationDays, vehicle.getType());
        
        BigDecimal taxable = baseTariff.add(helmetRsaFee).subtract(discountAmount);
        if (taxable.compareTo(BigDecimal.ZERO) < 0) taxable = BigDecimal.ZERO;
        
        BigDecimal gstAmount = taxable.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = taxable.add(gstAmount).setScale(2, RoundingMode.HALF_UP);
        
        String bookingRef = "RD-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();
        
        Booking booking = new Booking();
        booking.setBookingReference(bookingRef);
        booking.setUser(user);
        booking.setVehicle(vehicle);
        booking.setSelectedColor(req.selectedColor());
        booking.setPickupHub(req.pickupHub());
        booking.setStartDate(req.startDate());
        booking.setEndDate(req.endDate());
        booking.setDurationDays(durationDays);
        booking.setRentalType(isHourly ? "HOURLY" : "DAILY");
        booking.setDurationHours(durationHours);
        booking.setExtensionHours(0);
        booking.setBaseTariff(baseTariff);
        booking.setHelmetRsaFee(helmetRsaFee);
        booking.setDiscountAmount(discountAmount);
        booking.setGstAmount(gstAmount);
        booking.setTotalAmount(totalAmount);
        booking.setCouponCode(req.couponCode());
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setDeliveryMode(DeliveryMode.valueOf(req.deliveryMode().toUpperCase()));
        booking.setCreatedAt(LocalDateTime.now());
        booking.setUpdatedAt(LocalDateTime.now());
        
        booking = bookingRepository.save(booking);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            try {
                redisTemplate.opsForValue().set("idempotency:booking:" + idempotencyKey, booking.getId().toString(), Duration.ofHours(24));
            } catch (Exception ignored) {
            }
        }
        
        return mapToBookingResponse(booking);
    }

    public BookingResponse directBook(DirectBookingRequest req) {
        return directBook(req, req.idempotencyKey());
    }

    public BookingResponse directBook(DirectBookingRequest req, String idempotencyKey) {
        return directBook(req, idempotencyKey, null);
    }

    public BookingResponse directBook(DirectBookingRequest req, String idempotencyKey, UUID authenticatedUserId) {
        String requestIdentity = authenticatedUserId != null
                ? "user:" + authenticatedUserId
                : "guest:" + String.valueOf(req.customerEmail()).trim().toLowerCase() + ":" + String.valueOf(req.customerPhone()).replaceAll("\\D", "");
        String scopedIdempotencyKey = requestIdentity + ":" + idempotencyKey;
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            try {
                String existingBookingId = redisTemplate.opsForValue().get("idempotency:direct-booking:" + scopedIdempotencyKey);
                if (existingBookingId != null) return getBooking(UUID.fromString(existingBookingId));
            } catch (Exception ignored) {
                // Idempotency storage is best effort when Redis is unavailable.
            }
        }
        String email = req.customerEmail() != null ? req.customerEmail().trim().toLowerCase() : "";
        String phone = req.customerPhone() != null ? req.customerPhone().replaceAll("\\D", "") : "";
        if (phone.length() > 10) phone = phone.substring(phone.length() - 10);
        String name = req.customerName() != null && !req.customerName().isBlank()
                ? req.customerName().trim() : "Verified Rider";
        if (authenticatedUserId == null && (email.isBlank() || phone.isBlank())) {
            throw new IllegalArgumentException("Sign in or provide both an email address and phone number to book.");
        }

        User user = authenticatedUserId != null
                ? userRepository.findById(authenticatedUserId).orElseThrow(() -> new ResourceNotFoundException("User not found"))
                : userRepository.findByEmail(email).orElse(null);
        if (user == null && !phone.isBlank()) user = userRepository.findByPhone(phone).orElse(null);
        if (authenticatedUserId == null && user != null) {
            boolean emailMatches = email.equalsIgnoreCase(user.getEmail());
            boolean phoneMatches = phone.equals(user.getPhone());
            if (!emailMatches || !phoneMatches) {
                throw new org.springframework.security.access.AccessDeniedException("Sign in to book with this account's contact details.");
            }
        }
        if (user == null) {
            user = new User();
            user.setEmail(email);
            user.setPhone(phone);
            user.setFullName(name);
            user.setPasswordHash("DIRECT_BOOKING_GUEST");
            user.setRoles(java.util.Collections.singleton(com.renteridee.enums.Role.ROLE_RIDER));
            user.setIsActive(true);
            user = userRepository.save(user);
        }

        Vehicle vehicle = null;
        if (req.vehicleId() != null && !req.vehicleId().isBlank()) {
            try {
                UUID vUuid = UUID.fromString(req.vehicleId());
                vehicle = vehicleRepository.findById(vUuid).orElse(null);
            } catch (Exception ignored) {}
        }
        if (vehicle == null && req.vehicleModel() != null && !req.vehicleModel().isBlank()) {
            List<Vehicle> matches = vehicleRepository.findAll().stream()
                    .filter(v -> v.getModel().equalsIgnoreCase(req.vehicleModel().trim())
                            || v.getModel().toLowerCase().contains(req.vehicleModel().trim().toLowerCase())
                            || req.vehicleModel().trim().toLowerCase().contains(v.getModel().toLowerCase()))
                    .toList();
            vehicle = matches.stream().filter(v -> v.getModel().equalsIgnoreCase(req.vehicleModel().trim())).findFirst()
                    .orElse(matches.size() == 1 ? matches.get(0) : null);
        }
        if (vehicle == null) {
            throw new ResourceNotFoundException("Selected vehicle was not found in the live fleet. Refresh the catalog and try again.");
        }

        boolean isHourly = "HOURLY".equalsIgnoreCase(req.rentalType()) && req.durationHours() != null && req.durationHours() > 0;
        LocalDate startDate = req.startDate() != null ? req.startDate() : LocalDate.now();
        LocalDate endDate = req.endDate() != null ? req.endDate() : (isHourly ? startDate : startDate.plusDays(1));

        // Availability gate: owner-flagged unavailable / out-of-stock vehicles cannot be booked
        validateVehicleBookable(vehicle, startDate, endDate, isHourly);

        int durationDays = 1;
        Integer durationHours = isHourly ? req.durationHours() : null;
        BigDecimal baseTariff;
        BigDecimal helmetRsaFee;

        if (isHourly) {
            durationHours = req.durationHours();
            durationDays = (int) Math.ceil((double) durationHours / 24.0);
            if (durationDays < 1) durationDays = 1;
            BigDecimal hourlyRate = getEffectiveHourlyRate(vehicle);
            baseTariff = hourlyRate.multiply(new BigDecimal(durationHours));
            helmetRsaFee = new BigDecimal("49.00");
        } else {
            long daysBetween = ChronoUnit.DAYS.between(startDate, endDate);
            durationDays = daysBetween <= 0 ? 1 : (int) daysBetween;
            BigDecimal dailyRate = vehicle.getPricePerDay();
            baseTariff = dailyRate.multiply(new BigDecimal(durationDays));
            helmetRsaFee = new BigDecimal("149.00");
        }

        BigDecimal discountAmount = BigDecimal.ZERO;
        if (req.couponCode() != null && !req.couponCode().isBlank() && vehicle != null) {
            discountAmount = offerService.applyDiscount(req.couponCode(), baseTariff, durationDays, vehicle.getType());
        }

        BigDecimal taxable = baseTariff.add(helmetRsaFee).subtract(discountAmount);
        if (taxable.compareTo(BigDecimal.ZERO) < 0) taxable = BigDecimal.ZERO;

        BigDecimal gstAmount = taxable.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = taxable.add(gstAmount).setScale(2, RoundingMode.HALF_UP);

        String bookingRef = "RD-" + LocalDate.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase();

        Booking booking = new Booking();
        booking.setBookingReference(bookingRef);
        booking.setUser(user);
        booking.setVehicle(vehicle);
        booking.setSelectedColor("Standard");
        booking.setPickupHub(req.pickupHub() != null && !req.pickupHub().isBlank() ? req.pickupHub() : "City Hub Terminal");
        booking.setStartDate(startDate);
        booking.setEndDate(endDate);
        booking.setDurationDays(durationDays);
        DeliveryMode directDeliveryMode = DeliveryMode.HUB_PICKUP;
        if (req.deliveryMode() != null && !req.deliveryMode().isBlank()) {
            try {
                directDeliveryMode = DeliveryMode.valueOf(req.deliveryMode().toUpperCase());
            } catch (IllegalArgumentException ignored) {
                directDeliveryMode = DeliveryMode.HUB_PICKUP;
            }
        }
        booking.setDeliveryMode(directDeliveryMode);
        booking.setBaseTariff(baseTariff);
        booking.setHelmetRsaFee(helmetRsaFee);
        booking.setDiscountAmount(discountAmount);
        booking.setCouponCode(req.couponCode());
        booking.setGstAmount(gstAmount);
        booking.setTotalAmount(totalAmount);
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setRentalType(isHourly ? "HOURLY" : "DAILY");
        booking.setDurationHours(durationHours);
        booking.setExtensionHours(0);
        booking.setCreatedAt(LocalDateTime.now());
        booking.setUpdatedAt(LocalDateTime.now());

        Booking saved = bookingRepository.save(booking);
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            try {
                redisTemplate.opsForValue().set(
                        "idempotency:direct-booking:" + scopedIdempotencyKey,
                        saved.getId().toString(), Duration.ofHours(24));
            } catch (Exception ignored) {
                // Booking remains valid if the optional idempotency cache is unavailable.
            }
        }
        return mapToBookingResponse(saved);
    }
    
    public BookingResponse extendBooking(UUID userId, UUID bookingId, ExtendBookingRequest req) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (userId == null || booking.getUser() == null || !userId.equals(booking.getUser().getId())) {
            throw new org.springframework.security.access.AccessDeniedException("You cannot extend this booking");
        }
                
        int extraHours = req.additionalHours() != null ? req.additionalHours() : 2;
        BigDecimal hourlyRate = getEffectiveHourlyRate(booking.getVehicle());
        BigDecimal additionalTariff = hourlyRate.multiply(new BigDecimal(extraHours));
        BigDecimal extraGst = additionalTariff.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal additionalTotal = additionalTariff.add(extraGst).setScale(2, RoundingMode.HALF_UP);
        
        int currentExtension = booking.getExtensionHours() != null ? booking.getExtensionHours() : 0;
        booking.setExtensionHours(currentExtension + extraHours);
        booking.setExtendedAt(LocalDateTime.now());
        booking.setBaseTariff(booking.getBaseTariff().add(additionalTariff));
        booking.setGstAmount(booking.getGstAmount().add(extraGst));
        booking.setTotalAmount(booking.getTotalAmount().add(additionalTotal));
        booking.setUpdatedAt(LocalDateTime.now());
        
        if (booking.getStatus() == BookingStatus.COMPLETED) {
            booking.setStatus(BookingStatus.ACTIVE);
        }
        
        return mapToBookingResponse(bookingRepository.save(booking));
    }

    public BookingResponse getBooking(UUID bookingId) {
        return bookingRepository.findById(bookingId)
                .map(this::mapToBookingResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
    }

    public BookingResponse getBooking(UUID userId, UUID bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (userId == null || booking.getUser() == null || !userId.equals(booking.getUser().getId())) {
            throw new org.springframework.security.access.AccessDeniedException("You cannot view this booking");
        }
        return mapToBookingResponse(booking);
    }
    
    public List<BookingResponse> getMyBookings(UUID userId) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::mapToBookingResponse)
                .collect(Collectors.toList());
    }
    
    public BookingResponse updateBookingStatus(UUID userId, UUID bookingId, BookingStatus status, boolean isAdmin) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (!isAdmin && (userId == null || booking.getUser() == null || !userId.equals(booking.getUser().getId()))) {
            throw new org.springframework.security.access.AccessDeniedException("You cannot update this booking");
        }
        boolean validTransition = isAdmin || status == BookingStatus.CANCELLED
                && (booking.getStatus() == BookingStatus.PENDING_PAYMENT || booking.getStatus() == BookingStatus.CONFIRMED)
                || status == BookingStatus.COMPLETED && (booking.getStatus() == BookingStatus.ACTIVE || booking.getStatus() == BookingStatus.CONFIRMED)
                || status == BookingStatus.ACTIVE && booking.getStatus() == BookingStatus.CONFIRMED;
        if (!validTransition) {
            throw new IllegalArgumentException("Invalid booking status transition from " + booking.getStatus() + " to " + status);
        }
        booking.setStatus(status);
        booking.setUpdatedAt(LocalDateTime.now());
        return mapToBookingResponse(bookingRepository.save(booking));
    }
    
    public BookingResponse mapToBookingResponse(Booking b) {
        return new BookingResponse(
                b.getId(),
                b.getBookingReference(),
                b.getVehicle().getModel(),
                b.getVehicle().getBrand() != null ? b.getVehicle().getBrand().getName() : "Unknown",
                b.getVehicle().getImageUrl() != null ? b.getVehicle().getImageUrl() : "",
                b.getSelectedColor(),
                b.getPickupHub(),
                b.getStartDate(),
                b.getEndDate(),
                b.getDurationDays(),
                b.getBaseTariff(),
                b.getHelmetRsaFee(),
                b.getDiscountAmount(),
                b.getGstAmount(),
                b.getTotalAmount(),
                b.getCouponCode(),
                b.getStatus().name(),
                b.getDeliveryMode().name(),
                b.getCreatedAt(),
                b.getRentalType() != null ? b.getRentalType() : "DAILY",
                b.getDurationHours(),
                b.getExtensionHours() != null ? b.getExtensionHours() : 0,
                b.getExtendedAt()
        );
    }
}
