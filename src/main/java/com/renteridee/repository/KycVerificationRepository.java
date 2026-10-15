package com.renteridee.repository;

import com.renteridee.entity.KycVerification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface KycVerificationRepository extends JpaRepository<KycVerification, UUID> {
    Optional<KycVerification> findByLicenseNumber(String licenseNumber);
    boolean existsByLicenseNumber(String licenseNumber);

    /** Explicit join through the one-to-one to the user's id. */
    @Query("select k from KycVerification k where k.user.id = :userId")
    Optional<KycVerification> findByUserId(@Param("userId") UUID userId);
}
