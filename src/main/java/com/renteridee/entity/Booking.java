package com.renteridee.entity;

import com.renteridee.enums.BookingStatus;
import com.renteridee.enums.DeliveryMode;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "bookings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(unique = true)
    private String bookingReference;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    private String selectedColor;

    private String pickupHub;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer durationDays;

    @Builder.Default
    private String rentalType = "DAILY";

    private Integer durationHours;

    @Builder.Default
    private Integer extensionHours = 0;

    private LocalDateTime extendedAt;

    private BigDecimal baseTariff;

    private BigDecimal helmetRsaFee;

    private BigDecimal discountAmount;

    private BigDecimal gstAmount;

    private BigDecimal totalAmount;

    private String couponCode;

    @Enumerated(EnumType.STRING)
    private BookingStatus status;

    @Enumerated(EnumType.STRING)
    private DeliveryMode deliveryMode;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
