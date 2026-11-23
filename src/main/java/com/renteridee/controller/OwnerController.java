package com.renteridee.controller;

import com.renteridee.dto.owner.*;
import com.renteridee.security.UserPrincipal;
import com.renteridee.service.OwnerService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Owner & Developer portal APIs.
 *
 * DEVELOPER endpoints (/owner/emails) — only ROLE_DEVELOPER.
 * OWNER endpoints (/owner/**)          — any authenticated user; every query
 * and mutation is scoped to the caller's email inside OwnerService.
 */
@RestController
@RequestMapping("/api/v1/owner")
@Tag(name = "Owner Portal", description = "Fleet owner management, unavailability windows and Excel export")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class OwnerController {

    private final OwnerService ownerService;

    // ------------------------------------------------------------------
    // DEVELOPER only — manage who is an owner
    // ------------------------------------------------------------------

    @GetMapping("/emails")
    @PreAuthorize("hasRole('DEVELOPER')")
    public ResponseEntity<List<OwnerEmailResponse>> listOwnerEmails() {
        return ResponseEntity.ok(ownerService.listOwnerEmails());
    }

    @PostMapping("/emails")
    @PreAuthorize("hasRole('DEVELOPER')")
    public ResponseEntity<OwnerEmailResponse> addOwnerEmail(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody OwnerEmailRequest req) {
        String addedBy = principal.getUsername();
        return ResponseEntity.status(HttpStatus.CREATED).body(ownerService.addOwnerEmail(req, addedBy));
    }

    @DeleteMapping("/emails/{id}")
    @PreAuthorize("hasRole('DEVELOPER')")
    public ResponseEntity<Map<String, String>> removeOwnerEmail(@PathVariable UUID id) {
        ownerService.removeOwnerEmail(id);
        return ResponseEntity.ok(Map.of("message", "Owner email removed"));
    }

    // ------------------------------------------------------------------
    // OWNER — fleet & availability
    // ------------------------------------------------------------------

    @GetMapping("/my-vehicles")
    public ResponseEntity<List<OwnerVehicleResponse>> getMyVehicles(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ownerService.getMyVehicles(principal.getUsername()));
    }

    /** List a new vehicle: JSON "vehicle" part + required "image" part (JPEG/PNG/WEBP, max 5 MB). */
    @PostMapping(value = "/vehicles", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<OwnerVehicleResponse> addVehicle(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestPart("vehicle") NewVehicleRequest req,
            @RequestPart("image") MultipartFile image) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ownerService.addVehicle(principal.getUsername(), req, image));
    }

    @PatchMapping("/vehicles/{id}/availability")
    public ResponseEntity<OwnerVehicleResponse> updateAvailability(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody VehicleAvailabilityRequest req) {
        return ResponseEntity.ok(ownerService.updateVehicleAvailability(principal.getUsername(), id, req));
    }

    @PostMapping("/vehicles/{id}/blackouts")
    public ResponseEntity<BlackoutResponse> addBlackout(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody BlackoutRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ownerService.addBlackout(principal.getUsername(), id, req));
    }

    @GetMapping("/vehicles/{id}/blackouts")
    public ResponseEntity<List<BlackoutResponse>> getBlackouts(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id) {
        return ResponseEntity.ok(ownerService.getVehicleBlackouts(principal.getUsername(), id));
    }

    @DeleteMapping("/blackouts/{id}")
    public ResponseEntity<Map<String, String>> removeBlackout(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID id) {
        ownerService.removeBlackout(principal.getUsername(), id);
        return ResponseEntity.ok(Map.of("message", "Blackout window removed"));
    }

    // ------------------------------------------------------------------
    // OWNER — bookings & one-click Excel download
    // ------------------------------------------------------------------

    @GetMapping("/my-bookings")
    public ResponseEntity<List<Map<String, Object>>> getMyBookings(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ownerService.getMyBookingSummaries(principal.getUsername()));
    }

    @GetMapping("/my-bookings/export")
    public ResponseEntity<byte[]> exportBookingsExcel(@AuthenticationPrincipal UserPrincipal principal) {
        byte[] xlsx = ownerService.exportBookingsExcel(principal.getUsername());
        String fileName = ownerService.buildExportFileName(principal.getUsername());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(xlsx);
    }
}
