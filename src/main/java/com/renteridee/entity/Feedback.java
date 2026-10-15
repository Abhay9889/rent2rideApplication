package com.renteridee.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "feedbacks")
@Getter
@Setter
@NoArgsConstructor
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "vehicle_id")
    private String vehicleId;

    @Column(name = "vehicle_model", nullable = false)
    private String vehicleModel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "user_name", nullable = false)
    private String userName;

    @Column(nullable = false)
    private Double rating;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String comment;

    @Column(name = "ride_hours")
    private Integer rideHours;

    @Column(name = "booking_reference")
    private String bookingReference;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();
}
