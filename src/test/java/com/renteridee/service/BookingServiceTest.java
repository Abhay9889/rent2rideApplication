package com.renteridee.service;

import com.renteridee.dto.booking.BookingResponse;
import com.renteridee.dto.booking.CreateBookingRequest;
import com.renteridee.dto.booking.QuoteRequest;
import com.renteridee.dto.booking.QuoteResponse;
import com.renteridee.entity.Booking;
import com.renteridee.entity.Brand;
import com.renteridee.entity.User;
import com.renteridee.entity.Vehicle;
import com.renteridee.enums.BookingStatus;
import com.renteridee.enums.DeliveryMode;
import com.renteridee.enums.VehicleCategory;
import com.renteridee.enums.VehicleType;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.BookingRepository;
import com.renteridee.repository.UserRepository;
import com.renteridee.repository.VehicleBlackoutRepository;
import com.renteridee.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OfferService offerService;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private VehicleBlackoutRepository vehicleBlackoutRepository;

    @InjectMocks
    private BookingService bookingService;

    private User sampleUser;
    private Vehicle sampleVehicle;
    private Brand sampleBrand;
    private UUID vehicleId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        vehicleId = UUID.randomUUID();

        sampleUser = User.builder()
                .id(userId)
                .email("rider@renteridee.com")
                .fullName("Rider One")
                .phone("9876543210")
                .build();

        sampleBrand = Brand.builder()
                .id("honda")
                .name("Honda")
                .type(VehicleType.BIKE)
                .build();

        sampleVehicle = Vehicle.builder()
                .id(vehicleId)
                .brand(sampleBrand)
                .model("H'ness CB350 RS")
                .type(VehicleType.BIKE)
                .category(VehicleCategory.CRUISER)
                .pricePerDay(new BigDecimal("1500.00"))
                .isAvailable(true)
                .build();
    }

    @Test
    @DisplayName("calculateQuote: Itemizes base tariff, RSA fee, GST 18%")
    void calculateQuote_Success() {
        when(vehicleRepository.findById(vehicleId)).thenReturn(Optional.of(sampleVehicle));

        LocalDate start = LocalDate.now().plusDays(1);
        LocalDate end = start.plusDays(2); // 2 days -> base tariff 3000.00

        QuoteRequest request = new QuoteRequest(vehicleId, start, end, null, "HUB_PICKUP");
        QuoteResponse quote = bookingService.calculateQuote(request);

        assertNotNull(quote);
        assertEquals(2, quote.durationDays());
        assertEquals(new BigDecimal("3000.00"), quote.baseTariff());
        assertEquals(new BigDecimal("149.00"), quote.helmetRsaFee());
        // Taxable = 3149.00, GST 18% = 566.82, Total = 3715.82
        assertEquals(new BigDecimal("566.82"), quote.gstAmount());
        assertEquals(new BigDecimal("3715.82"), quote.totalAmount());
    }

    @Test
    @DisplayName("calculateQuote: Applies coupon discount correctly")
    void calculateQuote_WithCoupon_AppliesDiscount() {
        when(vehicleRepository.findById(vehicleId)).thenReturn(Optional.of(sampleVehicle));
        when(offerService.calculateDiscount(eq("FIRST500"), any(), anyInt(), any()))
                .thenReturn(new BigDecimal("500.00"));

        LocalDate start = LocalDate.now().plusDays(1);
        LocalDate end = start.plusDays(2);

        QuoteRequest request = new QuoteRequest(vehicleId, start, end, "FIRST500", "HUB_PICKUP");
        QuoteResponse quote = bookingService.calculateQuote(request);

        assertNotNull(quote);
        assertEquals(new BigDecimal("500.00"), quote.discountAmount());
        assertEquals("FIRST500", quote.couponApplied());
    }

    @Test
    @DisplayName("calculateQuote: Invalid dates throw IllegalArgumentException")
    void calculateQuote_InvalidDates_ThrowsIllegalArgumentException() {
        LocalDate start = LocalDate.now().plusDays(2);
        LocalDate end = start; // 0 duration

        QuoteRequest request = new QuoteRequest(vehicleId, start, end, null, "HUB_PICKUP");
        when(vehicleRepository.findById(vehicleId)).thenReturn(Optional.of(sampleVehicle));

        assertThrows(IllegalArgumentException.class, () -> bookingService.calculateQuote(request));
    }

    @Test
    @DisplayName("createBooking: Successfully creates booking in PENDING_PAYMENT status")
    void createBooking_Success() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));
        when(vehicleRepository.findById(vehicleId)).thenReturn(Optional.of(sampleVehicle));
        when(offerService.applyDiscount(any(), any(), anyInt(), any())).thenReturn(BigDecimal.ZERO);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(i -> {
            Booking b = i.getArgument(0);
            b.setId(UUID.randomUUID());
            return b;
        });

        LocalDate start = LocalDate.now().plusDays(1);
        LocalDate end = start.plusDays(2);

        CreateBookingRequest req = new CreateBookingRequest(
                vehicleId, "Precious Red Metallic", "BKC Hub", start, end, null, "DOORSTEP", null
        );

        BookingResponse response = bookingService.createBooking(userId, req);

        assertNotNull(response);
        assertEquals(BookingStatus.PENDING_PAYMENT.name(), response.status());
        assertEquals("BKC Hub", response.pickupHub());
        assertEquals(DeliveryMode.DOORSTEP.name(), response.deliveryMode());
    }

    @Test
    @DisplayName("createBooking: Idempotency-Key returns cached booking when available")
    void createBooking_IdempotencyKey_ReturnsExistingBooking() {
        UUID existingBookingId = UUID.randomUUID();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("idempotency:booking:IDEM-12345")).thenReturn(existingBookingId.toString());

        Booking existingBooking = Booking.builder()
                .id(existingBookingId)
                .bookingReference("RD-2026-X8219")
                .vehicle(sampleVehicle)
                .user(sampleUser)
                .selectedColor("Black")
                .pickupHub("BKC")
                .startDate(LocalDate.now().plusDays(1))
                .endDate(LocalDate.now().plusDays(3))
                .durationDays(2)
                .baseTariff(new BigDecimal("3000.00"))
                .helmetRsaFee(new BigDecimal("149.00"))
                .discountAmount(BigDecimal.ZERO)
                .gstAmount(new BigDecimal("566.82"))
                .totalAmount(new BigDecimal("3715.82"))
                .status(BookingStatus.PENDING_PAYMENT)
                .deliveryMode(DeliveryMode.HUB_PICKUP)
                .createdAt(LocalDateTime.now())
                .build();

        when(bookingRepository.findById(existingBookingId)).thenReturn(Optional.of(existingBooking));

        LocalDate start = LocalDate.now().plusDays(1);
        LocalDate end = start.plusDays(3);
        CreateBookingRequest req = new CreateBookingRequest(
                vehicleId, "Black", "BKC", start, end, null, "HUB_PICKUP", "IDEM-12345"
        );

        BookingResponse response = bookingService.createBooking(userId, req, "IDEM-12345");

        assertNotNull(response);
        assertEquals("RD-2026-X8219", response.bookingReference());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    @DisplayName("getBooking: Existing booking returns BookingResponse")
    void getBooking_Success() {
        UUID bookingId = UUID.randomUUID();
        Booking booking = Booking.builder()
                .id(bookingId)
                .bookingReference("RD-2026-00001")
                .vehicle(sampleVehicle)
                .user(sampleUser)
                .selectedColor("Red")
                .pickupHub("BKC")
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusDays(1))
                .durationDays(1)
                .baseTariff(new BigDecimal("1500.00"))
                .helmetRsaFee(new BigDecimal("149.00"))
                .discountAmount(BigDecimal.ZERO)
                .gstAmount(new BigDecimal("296.82"))
                .totalAmount(new BigDecimal("1945.82"))
                .status(BookingStatus.CONFIRMED)
                .deliveryMode(DeliveryMode.HUB_PICKUP)
                .createdAt(LocalDateTime.now())
                .build();

        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(booking));

        BookingResponse res = bookingService.getBooking(bookingId);
        assertNotNull(res);
        assertEquals("RD-2026-00001", res.bookingReference());
    }

    @Test
    @DisplayName("getBooking: Non-existent booking throws ResourceNotFoundException")
    void getBooking_NotFound_ThrowsResourceNotFoundException() {
        UUID nonExistentId = UUID.randomUUID();
        when(bookingRepository.findById(nonExistentId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bookingService.getBooking(nonExistentId));
    }

    @Test
    @DisplayName("getMyBookings: Returns list of user ride passes")
    void getMyBookings_Success() {
        Booking booking = Booking.builder()
                .id(UUID.randomUUID())
                .bookingReference("RD-2026-00002")
                .vehicle(sampleVehicle)
                .user(sampleUser)
                .selectedColor("Red")
                .pickupHub("BKC")
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusDays(2))
                .durationDays(2)
                .baseTariff(new BigDecimal("3000.00"))
                .helmetRsaFee(new BigDecimal("149.00"))
                .discountAmount(BigDecimal.ZERO)
                .gstAmount(new BigDecimal("566.82"))
                .totalAmount(new BigDecimal("3715.82"))
                .status(BookingStatus.CONFIRMED)
                .deliveryMode(DeliveryMode.HUB_PICKUP)
                .createdAt(LocalDateTime.now())
                .build();

        when(bookingRepository.findByUserIdOrderByCreatedAtDesc(userId)).thenReturn(List.of(booking));

        List<BookingResponse> list = bookingService.getMyBookings(userId);
        assertNotNull(list);
        assertEquals(1, list.size());
    }
}
