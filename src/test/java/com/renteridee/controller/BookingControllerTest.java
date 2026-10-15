package com.renteridee.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.renteridee.dto.booking.BookingResponse;
import com.renteridee.dto.booking.CreateBookingRequest;
import com.renteridee.dto.booking.QuoteRequest;
import com.renteridee.dto.booking.QuoteResponse;
import com.renteridee.entity.User;
import com.renteridee.enums.BookingStatus;
import com.renteridee.enums.DeliveryMode;
import com.renteridee.enums.Role;
import com.renteridee.exception.GlobalExceptionHandler;
import com.renteridee.security.UserPrincipal;
import com.renteridee.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class BookingControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Mock
    private BookingService bookingService;

    @InjectMocks
    private BookingController bookingController;

    private User sampleUser;
    private UserPrincipal testPrincipal;
    private UUID vehicleId;
    private BookingResponse sampleBookingResponse;

    @BeforeEach
    void setUp() {
        UUID userId = UUID.randomUUID();
        vehicleId = UUID.randomUUID();

        sampleUser = User.builder()
                .id(userId)
                .email("rider@renteridee.com")
                .fullName("Test Rider")
                .phone("9876543210")
                .isActive(true)
                .roles(new HashSet<>(Set.of(Role.ROLE_RIDER)))
                .build();
        testPrincipal = new UserPrincipal(sampleUser);

        sampleBookingResponse = new BookingResponse(
                UUID.randomUUID(), "RD-2026-X8219", "H'ness CB350 RS", "Honda",
                "https://cdn.renteridee.com/bike.png", "Precious Red Metallic", "BKC Hub",
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), 2,
                new BigDecimal("3000.00"), new BigDecimal("149.00"), BigDecimal.ZERO,
                new BigDecimal("566.82"), new BigDecimal("3715.82"), null,
                BookingStatus.PENDING_PAYMENT.name(), DeliveryMode.HUB_PICKUP.name(),
                LocalDateTime.now()
        );

        HandlerMethodArgumentResolver principalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                return testPrincipal;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(bookingController)
                .setCustomArgumentResolvers(principalResolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/bookings/calculate-quote: Returns 200 OK with quote")
    void calculateQuote_Returns200() throws Exception {
        QuoteRequest request = new QuoteRequest(
                vehicleId, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), null, "HUB_PICKUP"
        );

        QuoteResponse response = new QuoteResponse(
                "H'ness CB350 RS", "Honda", 2, new BigDecimal("3000.00"),
                new BigDecimal("149.00"), BigDecimal.ZERO, null,
                new BigDecimal("566.82"), new BigDecimal("3715.82"), "Quote generated"
        );

        when(bookingService.calculateQuote(any(QuoteRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/bookings/calculate-quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicleModel").value("H'ness CB350 RS"))
                .andExpect(jsonPath("$.totalAmount").value(3715.82));
    }

    @Test
    @DisplayName("POST /api/v1/bookings: Creates booking returns 200 OK")
    void createBooking_Returns200() throws Exception {
        CreateBookingRequest request = new CreateBookingRequest(
                vehicleId, "Precious Red Metallic", "BKC Hub",
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(3),
                null, "HUB_PICKUP", "IDEM-TEST"
        );

        when(bookingService.createBooking(eq(sampleUser.getId()), any(CreateBookingRequest.class), anyString()))
                .thenReturn(sampleBookingResponse);

        mockMvc.perform(post("/api/v1/bookings")
                        .header("Idempotency-Key", "IDEM-TEST")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingReference").value("RD-2026-X8219"))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    @DisplayName("GET /api/v1/bookings/{id}: Returns 200 OK")
    void getBooking_Returns200() throws Exception {
        UUID bookingId = sampleBookingResponse.id();
        when(bookingService.getBooking(sampleUser.getId(), bookingId)).thenReturn(sampleBookingResponse);

        mockMvc.perform(get("/api/v1/bookings/" + bookingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingReference").value("RD-2026-X8219"));
    }

    @Test
    @DisplayName("PATCH /api/v1/bookings/{id}/status: Persists a customer status transition")
    void updateBookingStatus_Returns200() throws Exception {
        UUID bookingId = sampleBookingResponse.id();
        when(bookingService.updateBookingStatus(sampleUser.getId(), bookingId, BookingStatus.CANCELLED, false))
                .thenReturn(sampleBookingResponse);

        mockMvc.perform(patch("/api/v1/bookings/" + bookingId + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingReference").value("RD-2026-X8219"));
    }

    @Test
    @DisplayName("GET /api/v1/bookings/my-bookings: Returns user ride passes")
    void getMyBookings_Returns200() throws Exception {
        when(bookingService.getMyBookings(sampleUser.getId())).thenReturn(List.of(sampleBookingResponse));

        mockMvc.perform(get("/api/v1/bookings/my-bookings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}
