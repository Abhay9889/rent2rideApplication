package com.renteridee.repository;

import com.renteridee.entity.OwnerEmail;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OwnerEmailRepository extends JpaRepository<OwnerEmail, UUID> {

    Optional<OwnerEmail> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<OwnerEmail> findAllByIsActiveTrueOrderByCreatedAtDesc();

    List<OwnerEmail> findAllByOrderByCreatedAtDesc();
}
