package com.renteridee.repository;

import com.renteridee.entity.Offer;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OfferRepository extends JpaRepository<Offer, UUID> {
    Optional<Offer> findByCodeAndIsActiveTrue(String code);
    List<Offer> findByIsActiveTrue();
    List<Offer> findByIsActiveTrueAndValidTillAfter(LocalDate date);
}

