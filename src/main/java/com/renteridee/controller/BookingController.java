package com.renteridee.controller;

import com.renteridee.dto.booking.*;
import com.renteridee.security.UserPrincipal;
import com.renteridee.service.BookingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bookings")
@Tag(name="Bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping("/calculate-quote")
    public ResponseEntity<QuoteResponse> calculateQuote(@Valid @RequestBody QuoteRequest req) {
        return ResponseEntity.ok(bookingService.calculateQuote(req));
    }

    @PostMapping("/direct-book")
    public ResponseEntity<BookingResponse> directBook(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody DirectBookingRequest req,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        String effectiveKey = idempotencyKey != null && !idempotencyKey.isBlank() ? idempotencyKey : req.idempotencyKey();
        UUID userId = principal != null ? principal.getUser().getId() : null;
        return ResponseEntity.ok(bookingService.directBook(req, effectiveKey, userId));
    }

    @PostMapping({"", "/"})
    public ResponseEntity<BookingResponse> createBooking(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateBookingRequest req,
            @RequestHeader(value="Idempotency-Key", required=false) String idempotencyKey) {
            
        String effectiveKey = (idempotencyKey != null && !idempotencyKey.isBlank()) 
                ? idempotencyKey : req.idempotencyKey();
        UUID userId = principal != null ? principal.getUser().getId() : null;
        return ResponseEntity.ok(bookingService.createBooking(userId, req, effectiveKey));
    }

    @PostMapping("/{id}/extend")
    public ResponseEntity<BookingResponse> extendBooking(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody ExtendBookingRequest req) {
        UUID userId = principal != null ? principal.getUser().getId() : null;
        return ResponseEntity.ok(bookingService.extendBooking(userId, id, req));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<BookingResponse> updateBookingStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateBookingStatusRequest req) {
        boolean isAdmin = principal.getAuthorities().stream().anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        return ResponseEntity.ok(bookingService.updateBookingStatus(principal.getUser().getId(), id, req.status(), isAdmin));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BookingResponse> getBooking(
            @AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        return ResponseEntity.ok(bookingService.getBooking(principal.getUser().getId(), id));
    }

    @GetMapping("/my-bookings")
    public ResponseEntity<List<BookingResponse>> getMyBookings(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(bookingService.getMyBookings(principal.getUser().getId()));
    }
}
