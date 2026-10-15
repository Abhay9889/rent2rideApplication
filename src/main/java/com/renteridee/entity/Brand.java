package com.renteridee.entity;

import com.renteridee.enums.VehicleType;
import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Entity
@Table(name = "brands")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Brand {

    @Id
    private String id;

    private String name;

    @Enumerated(EnumType.STRING)
    private VehicleType type;

    private String logoUrl;

    private String tagline;

    private String brandColor;

    private String defaultCoupon;

    @OneToMany(mappedBy = "brand", cascade = CascadeType.ALL)
    private List<Vehicle> vehicles;
}
