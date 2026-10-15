package com.renteridee.dto.user;

import java.time.LocalDateTime;

public record KycInfo(
        String licenseNumber,
        String licenseStatus,
        String allowedVehicleClasses,
        String aadhaarMasked,
        String aadhaarKycStatus,
        boolean zeroDepositEligible,
        LocalDateTime verifiedAt,
        String collegeIdUrl,
        String dlPhotoUrl
) {}
