package com.renteridee.entity;

import com.renteridee.enums.CategoryRestriction;
import com.renteridee.enums.DiscountType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "offers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Offer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(unique = true)
    private String code;

    @Enumerated(EnumType.STRING)
    private DiscountType discountType;

    private BigDecimal discountValue;

    private Integer minDurationDays;

    @Enumerated(EnumType.STRING)
    private CategoryRestriction categoryRestriction;

    private LocalDate validTill;

    private Integer usageLimit;

    @Builder.Default
    private Integer currentUsage = 0;

    private Boolean isActive;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
