package com.renteridee.service;

import com.renteridee.dto.owner.*;
import com.renteridee.entity.Booking;
import com.renteridee.entity.OwnerEmail;
import com.renteridee.entity.PaymentTransaction;
import com.renteridee.entity.Vehicle;
import com.renteridee.entity.VehicleBlackout;
import com.renteridee.exception.DuplicateResourceException;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Fleet-owner portal business logic.
 *
 * ROLE_DEVELOPER manages the owner_emails registry; ROLE_OWNER users manage
 * their own vehicles: availability / stock, unavailability windows, bookings
 * and the one-click Excel (.xlsx) download of all their reservations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OwnerService {

    private static final DateTimeFormatter EXCEL_TS = DateTimeFormatter.ofPattern("dd-MMM-yyyy hh:mm a");

    private final OwnerEmailRepository ownerEmailRepository;
    private final VehicleRepository vehicleRepository;
    private final VehicleBlackoutRepository blackoutRepository;
    private final BookingRepository bookingRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;

    // ------------------------------------------------------------------
    // Developer: owner email registry
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<OwnerEmailResponse> listOwnerEmails() {
        return ownerEmailRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toEmailResponse)
                .toList();
    }

    @Transactional
    public OwnerEmailResponse addOwnerEmail(OwnerEmailRequest req, String addedBy) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (ownerEmailRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Owner email is already registered: " + email);
        }
        OwnerEmail owner = OwnerEmail.builder()
                .email(email)
                .displayName(req.displayName() != null && !req.displayName().isBlank() ? req.displayName().trim() : null)
                .note(req.note())
                .isActive(true)
                .addedBy(addedBy)
                .build();
        return toEmailResponse(ownerEmailRepository.save(owner));
    }

    @Transactional
    public void removeOwnerEmail(UUID id) {
        if (!ownerEmailRepository.existsById(id)) {
            throw new ResourceNotFoundException("Owner email entry not found");
        }
        ownerEmailRepository.deleteById(id);
    }

    // ------------------------------------------------------------------
    // Owner: my fleet
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<OwnerVehicleResponse> getMyVehicles(String ownerEmail) {
        return vehicleRepository.findAll().stream()
                .filter(v -> isOwnedBy(v, ownerEmail))
                .map(this::toVehicleResponse)
                .toList();
    }

    @Transactional
    public OwnerVehicleResponse updateVehicleAvailability(String ownerEmail, UUID vehicleId,
                                                          VehicleAvailabilityRequest req) {
        Vehicle vehicle = getOwnedVehicleOrThrow(ownerEmail, vehicleId);
        if (req.isAvailable() != null) {
            vehicle.setIsAvailable(req.isAvailable());
        }
        if (req.stockCount() != null) {
            vehicle.setStockCount(req.stockCount());
            // stock zeroed -> vehicle cannot be booked either
            if (req.stockCount() == 0) {
                vehicle.setIsAvailable(false);
            }
        }
        vehicleRepository.save(vehicle);
        return toVehicleResponse(vehicle);
    }

    // ------------------------------------------------------------------
    // Owner: unavailability windows
    // ------------------------------------------------------------------

    @Transactional
    public BlackoutResponse addBlackout(String ownerEmail, UUID vehicleId, BlackoutRequest req) {
        Vehicle vehicle = getOwnedVehicleOrThrow(ownerEmail, vehicleId);
        LocalDateTime startsAt = parseDateTime(req.startsAt(), "startsAt");
        LocalDateTime endsAt = parseDateTime(req.endsAt(), "endsAt");
        if (!endsAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("End time must be after the start time.");
        }
        VehicleBlackout blackout = VehicleBlackout.builder()
                .vehicle(vehicle)
                .startsAt(startsAt)
                .endsAt(endsAt)
                .reason(req.reason() != null && !req.reason().isBlank() ? req.reason().trim() : null)
                .build();
        blackout = blackoutRepository.save(blackout);
        return toBlackoutResponse(blackout);
    }

    @Transactional(readOnly = true)
    public List<BlackoutResponse> getVehicleBlackouts(String ownerEmail, UUID vehicleId) {
        Vehicle vehicle = getOwnedVehicleOrThrow(ownerEmail, vehicleId);
        return blackoutRepository.findByVehicleIdOrderByStartsAtDesc(vehicle.getId()).stream()
                .map(this::toBlackoutResponse)
                .toList();
    }

    @Transactional
    public void removeBlackout(String ownerEmail, UUID blackoutId) {
        VehicleBlackout blackout = blackoutRepository.findById(blackoutId)
                .orElseThrow(() -> new ResourceNotFoundException("Blackout window not found"));
        if (!isOwnedBy(blackout.getVehicle(), ownerEmail)) {
            throw new AccessDeniedException("You do not manage this vehicle.");
        }
        blackoutRepository.delete(blackout);
    }

    // ------------------------------------------------------------------
    // Owner: bookings + one-click Excel export
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Booking> getMyBookings(String ownerEmail) {
        List<UUID> vehicleIds = getOwnedVehicleIds(ownerEmail);
        if (vehicleIds.isEmpty()) return List.of();
        return bookingRepository.findByVehicleIdInOrderByCreatedAtDesc(vehicleIds);
    }

    /**
     * Flat summary rows for the owner dashboard table. Mapping happens INSIDE
     * the read-only transaction so the lazy rider/vehicle relations resolve.
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMyBookingSummaries(String ownerEmail) {
        return getMyBookings(ownerEmail).stream()
                .map(this::toBookingSummary)
                .collect(Collectors.toList());
    }

    private Map<String, Object> toBookingSummary(Booking b) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("id", b.getId().toString());
        m.put("bookingReference", b.getBookingReference() != null ? b.getBookingReference() : "");
        m.put("riderName", b.getUser() != null && b.getUser().getFullName() != null ? b.getUser().getFullName() : "Guest");
        m.put("riderEmail", b.getUser() != null && b.getUser().getEmail() != null ? b.getUser().getEmail() : "");
        m.put("vehicleModel", b.getVehicle() != null ? b.getVehicle().getModel() : "");
        m.put("startDate", b.getStartDate() != null ? b.getStartDate().toString() : "");
        m.put("endDate", b.getEndDate() != null ? b.getEndDate().toString() : "");
        m.put("rentalType", b.getRentalType() != null ? b.getRentalType() : "DAILY");
        m.put("durationHours", b.getDurationHours() != null ? b.getDurationHours() : 0);
        m.put("durationDays", b.getDurationDays() != null ? b.getDurationDays() : 1);
        m.put("totalAmount", b.getTotalAmount() != null ? b.getTotalAmount() : java.math.BigDecimal.ZERO);
        m.put("status", b.getStatus() != null ? b.getStatus().name() : "");
        m.put("createdAt", b.getCreatedAt() != null
                ? b.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : "");
        return m;
    }

    /** Builds the .xlsx workbook the owner downloads with a single click. */
    @Transactional(readOnly = true)
    public byte[] exportBookingsExcel(String ownerEmail) {
        List<Booking> bookings = getMyBookings(ownerEmail);

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Owner Bookings");

            // Header styling
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] headers = {
                    "Booking Ref", "Rider Name", "Rider Email", "Rider Phone",
                    "Vehicle", "Brand", "Rental Type", "Duration",
                    "Start Date", "End Date", "Pickup Hub",
                    "Base Tariff (INR)", "RSA/Helmet Fee (INR)", "Discount (INR)",
                    "GST (INR)", "Total (INR)", "Coupon",
                    "Payment Status", "Booking Status", "Booked On"
            };
            Row header = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            CellStyle moneyStyle = workbook.createCellStyle();
            DataFormat moneyFormat = workbook.createDataFormat();
            moneyStyle.setDataFormat(moneyFormat.getFormat("#,##0.00"));

            int rowIdx = 1;
            for (Booking b : bookings) {
                Row row = sheet.createRow(rowIdx++);
                int c = 0;
                row.createCell(c++).setCellValue(safe(b.getBookingReference()));
                row.createCell(c++).setCellValue(b.getUser() != null ? safe(b.getUser().getFullName()) : "Guest");
                row.createCell(c++).setCellValue(b.getUser() != null ? safe(b.getUser().getEmail()) : "");
                row.createCell(c++).setCellValue(b.getUser() != null ? safe(b.getUser().getPhone()) : "");
                row.createCell(c++).setCellValue(b.getVehicle() != null ? safe(b.getVehicle().getModel()) : "");
                row.createCell(c++).setCellValue(b.getVehicle() != null && b.getVehicle().getBrand() != null
                        ? safe(b.getVehicle().getBrand().getName()) : "");
                row.createCell(c++).setCellValue(safe(b.getRentalType()) + (b.getDurationHours() != null
                        && b.getDurationHours() > 0 ? " (" + b.getDurationHours() + "h)" : ""));
                row.createCell(c++).setCellValue((b.getDurationDays() != null ? b.getDurationDays() : 1) + " day(s)");
                row.createCell(c++).setCellValue(b.getStartDate() != null ? b.getStartDate().toString() : "");
                row.createCell(c++).setCellValue(b.getEndDate() != null ? b.getEndDate().toString() : "");
                row.createCell(c++).setCellValue(safe(b.getPickupHub()));
                createMoneyCell(row, c++, b.getBaseTariff(), moneyStyle);
                createMoneyCell(row, c++, b.getHelmetRsaFee(), moneyStyle);
                createMoneyCell(row, c++, b.getDiscountAmount(), moneyStyle);
                createMoneyCell(row, c++, b.getGstAmount(), moneyStyle);
                createMoneyCell(row, c++, b.getTotalAmount(), moneyStyle);
                row.createCell(c++).setCellValue(safe(b.getCouponCode()));
                row.createCell(c++).setCellValue(paymentTransactionRepository
                        .findByBookingIdOrderByCreatedAtDesc(b.getId()).stream()
                        .findFirst()
                        .map(pt -> pt.getStatus() != null ? pt.getStatus().name() : "UNKNOWN")
                        .orElse("NO_TXN"));
                row.createCell(c++).setCellValue(b.getStatus() != null ? b.getStatus().name() : "");
                row.createCell(c++).setCellValue(b.getCreatedAt() != null ? b.getCreatedAt().format(EXCEL_TS) : "");
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }
            sheet.createFreezePane(0, 1);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to generate Excel export: " + e.getMessage(), e);
        }
    }

    /** Public filename for the export. */
    public String buildExportFileName(String ownerEmail) {
        String handle = ownerEmail.split("@")[0].replaceAll("[^a-zA-Z0-9]", "");
        return "rente-ridee-bookings-" + handle + "-" + LocalDate.now() + ".xlsx";
    }

    // ------------------------------------------------------------------
    // Access helpers
    // ------------------------------------------------------------------

    /** Owner sees only their fleet; the developer sees everything. */
    public boolean isOwnedBy(Vehicle vehicle, String email) {
        if (email == null || vehicle == null) return false;
        if ("developer@renteridee.in".equalsIgnoreCase(email)) return true;
        return vehicle.getOwnerEmail() != null && vehicle.getOwnerEmail().equalsIgnoreCase(email);
    }

    private Vehicle getOwnedVehicleOrThrow(String ownerEmail, UUID vehicleId) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        if (!isOwnedBy(vehicle, ownerEmail)) {
            throw new AccessDeniedException("You do not manage this vehicle.");
        }
        return vehicle;
    }

    private List<UUID> getOwnedVehicleIds(String ownerEmail) {
        return vehicleRepository.findAll().stream()
                .filter(v -> isOwnedBy(v, ownerEmail))
                .map(Vehicle::getId)
                .toList();
    }

    private LocalDateTime parseDateTime(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        try {
            return LocalDateTime.parse(value.trim(), DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException e) {
            try {
                return LocalDate.parse(value.trim()).atStartOfDay();
            } catch (DateTimeParseException ignored) {
                throw new IllegalArgumentException(field + " must be an ISO datetime (yyyy-MM-ddTHH:mm)");
            }
        }
    }

    private OwnerEmailResponse toEmailResponse(OwnerEmail o) {
        return new OwnerEmailResponse(o.getId(), o.getEmail(), o.getDisplayName(), o.getNote(),
                Boolean.TRUE.equals(o.getIsActive()), o.getAddedBy(), o.getCreatedAt());
    }

    private BlackoutResponse toBlackoutResponse(VehicleBlackout b) {
        return new BlackoutResponse(b.getId(), b.getVehicle().getId(), b.getVehicle().getModel(),
                b.getStartsAt(), b.getEndsAt(), b.getReason());
    }

    private OwnerVehicleResponse toVehicleResponse(Vehicle v) {
        return new OwnerVehicleResponse(
                v.getId().toString(),
                v.getModel(),
                v.getBrand() != null ? v.getBrand().getName() : "",
                v.getType() != null ? v.getType().name() : "",
                v.getCategory() != null ? v.getCategory().name() : "",
                v.getImageUrl(),
                v.getPricePerDay() != null ? v.getPricePerDay().doubleValue() : 0d,
                v.getPricePerHour() != null ? v.getPricePerHour().doubleValue() : null,
                Boolean.TRUE.equals(v.getIsAvailable()),
                v.getStockCount() != null ? v.getStockCount() : 0,
                v.getLocation() != null ? v.getLocation() : "LPU",
                v.getOwnerEmail(),
                blackoutRepository.findByVehicleIdOrderByStartsAtDesc(v.getId()).stream()
                        .map(this::toBlackoutResponse)
                        .toList());
    }

    private void createMoneyCell(Row row, int col, java.math.BigDecimal value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value != null ? value.doubleValue() : 0d);
        cell.setCellStyle(style);
    }

    private String safe(String value) {
        return value != null ? value : "";
    }
}
