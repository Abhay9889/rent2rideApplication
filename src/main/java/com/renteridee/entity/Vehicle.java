package com.renteridee.entity;

import com.renteridee.enums.VehicleCategory;
import com.renteridee.enums.VehicleType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "vehicles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "brand_id")
    private Brand brand;

    private String model;

    @Enumerated(EnumType.STRING)
    private VehicleType type;

    @Enumerated(EnumType.STRING)
    private VehicleCategory category;

    private String engineCapacity;

    private String transmission;

    private Integer seats;

    /** Owner-written listing description / specifications. */
    @Column(columnDefinition = "TEXT")
    private String description;

    /** Petrol / Diesel / Electric / CNG (free text, owner-provided). */
    @Column(name = "fuel_type")
    private String fuelType;

    /** Owner-reported mileage, e.g. "35 kmpl". */
    private String mileage;

    private BigDecimal pricePerDay;

    private BigDecimal pricePerHour;

    private String imageUrl;

    private Boolean isAvailable;

    /** Fleet owner email — the logged-in user who listed the vehicle (no registry required). */
    @Column(name = "owner_email")
    private String ownerEmail;

    /** Units of this model the owner owns; 0 means out of stock. */
    @Column(name = "stock_count")
    @Builder.Default
    private Integer stockCount = 1;

    /** Single supported pickup location; defaults to the LPU campus hub. */
    @Column(name = "location")
    @Builder.Default
    private String location = "LPU";

    @OneToMany(mappedBy = "vehicle", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<VehicleColor> colors;
}
