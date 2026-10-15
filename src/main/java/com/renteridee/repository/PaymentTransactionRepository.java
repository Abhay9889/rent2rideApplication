package com.renteridee.repository;

import com.renteridee.entity.PaymentTransaction;
import com.renteridee.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {
    Optional<PaymentTransaction> findByTransactionRef(String transactionRef);
    Optional<PaymentTransaction> findByQrPayload(String qrPayload);
    Optional<PaymentTransaction> findByNpciTxnId(String npciTxnId);
    /** A booking can have several attempts (QR + Razorpay order) — latest first. */
    List<PaymentTransaction> findByBookingIdOrderByCreatedAtDesc(UUID bookingId);
    List<PaymentTransaction> findByBooking_User_IdOrderByCreatedAtDesc(UUID userId);
    List<PaymentTransaction> findByBookingIdAndStatus(UUID bookingId, PaymentStatus status);
    boolean existsByTransactionRef(String ref);
}
