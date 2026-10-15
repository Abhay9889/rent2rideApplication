package com.renteridee.entity;

import com.renteridee.enums.AadhaarKycStatus;
import com.renteridee.enums.LicenseStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "kyc_verifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KycVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(unique = true)
    private String licenseNumber;

    @Enumerated(EnumType.STRING)
    private LicenseStatus licenseStatus;

    private String allowedVehicleClasses;

    private String aadhaarMasked;

    @Enumerated(EnumType.STRING)
    private AadhaarKycStatus aadhaarKycStatus;

    @Builder.Default
    private Boolean zeroDepositEligible = true;

    private LocalDateTime verifiedAt;

    private String verifiedBy;

    /** Public Supabase Storage URL of the uploaded College ID image. */
    @Column(name = "college_id_url")
    private String collegeIdUrl;

    /** Public Supabase Storage URL of the uploaded Driving License photo. */
    @Column(name = "dl_photo_url")
    private String dlPhotoUrl;
}
