package com.renteridee.service;

import com.renteridee.dto.offer.OfferResponse;
import com.renteridee.dto.offer.ValidateCouponRequest;
import com.renteridee.dto.offer.ValidateCouponResponse;
import com.renteridee.entity.Offer;
import com.renteridee.enums.CategoryRestriction;
import com.renteridee.enums.DiscountType;
import com.renteridee.enums.VehicleType;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.OfferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OfferService {

    private final OfferRepository offerRepository;

    public List<OfferResponse> getActiveOffers() {
        return offerRepository.findByIsActiveTrueAndValidTillAfter(LocalDate.now().minusDays(1))
                .stream()
                .map(this::mapToOfferResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public ValidateCouponResponse validateCoupon(ValidateCouponRequest req) {
        Offer offer = offerRepository.findByCodeAndIsActiveTrue(req.couponCode())
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or inactive coupon code"));

        if (offer.getValidTill().isBefore(LocalDate.now())) {
            return new ValidateCouponResponse(false, offer.getCode(), offer.getDiscountType().name(), offer.getDiscountValue(), BigDecimal.ZERO, "Coupon expired");
        }

        if (offer.getUsageLimit() != null && offer.getCurrentUsage() >= offer.getUsageLimit()) {
            return new ValidateCouponResponse(false, offer.getCode(), offer.getDiscountType().name(), offer.getDiscountValue(), BigDecimal.ZERO, "Coupon usage limit reached");
        }

        long durationDays = java.time.temporal.ChronoUnit.DAYS.between(req.startDate(), req.endDate());
        if (durationDays < offer.getMinDurationDays()) {
            return new ValidateCouponResponse(false, offer.getCode(), offer.getDiscountType().name(), offer.getDiscountValue(), BigDecimal.ZERO, "Minimum duration required: " + offer.getMinDurationDays() + " days");
        }

        // Dummy check for vehicle type matching, assuming vehicle ID could tell us the type.
        // Actually, we'd need to fetch vehicle. But for ValidateCouponResponse we just return 0 for now.
        return new ValidateCouponResponse(true, offer.getCode(), offer.getDiscountType().name(), offer.getDiscountValue(), BigDecimal.ZERO, "Valid coupon");
    }

    public BigDecimal calculateDiscount(String couponCode, BigDecimal baseTariff, int durationDays, VehicleType vehicleType) {
        if (couponCode == null || couponCode.isBlank()) {
            return BigDecimal.ZERO;
        }

        Offer offer = offerRepository.findByCodeAndIsActiveTrue(couponCode).orElse(null);
        if (offer == null || offer.getValidTill().isBefore(LocalDate.now())) {
            return BigDecimal.ZERO;
        }

        if (offer.getUsageLimit() != null && offer.getCurrentUsage() >= offer.getUsageLimit()) {
            return BigDecimal.ZERO;
        }

        if (durationDays < offer.getMinDurationDays()) {
            return BigDecimal.ZERO;
        }

        if (offer.getCategoryRestriction() != CategoryRestriction.ALL) {
            if ((offer.getCategoryRestriction() == CategoryRestriction.BIKES && vehicleType != VehicleType.BIKE) ||
                (offer.getCategoryRestriction() == CategoryRestriction.CARS && vehicleType != VehicleType.CAR)) {
                return BigDecimal.ZERO;
            }
        }

        if (offer.getDiscountType() == DiscountType.FLAT) {
            return offer.getDiscountValue();
        } else {
            return baseTariff.multiply(offer.getDiscountValue()).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        }
    }

    @Transactional
    public BigDecimal applyDiscount(String couponCode, BigDecimal baseTariff, int durationDays, VehicleType vehicleType) {
        if (couponCode == null || couponCode.isBlank()) {
            return BigDecimal.ZERO;
        }

        Offer offer = offerRepository.findByCodeAndIsActiveTrue(couponCode)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or inactive coupon code"));

        if (offer.getValidTill().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Coupon expired");
        }

        if (offer.getUsageLimit() != null && offer.getCurrentUsage() >= offer.getUsageLimit()) {
            throw new IllegalArgumentException("Coupon usage limit reached");
        }

        if (durationDays < offer.getMinDurationDays()) {
            throw new IllegalArgumentException("Minimum duration required: " + offer.getMinDurationDays() + " days");
        }

        if (offer.getCategoryRestriction() != CategoryRestriction.ALL) {
            if ((offer.getCategoryRestriction() == CategoryRestriction.BIKES && vehicleType != VehicleType.BIKE) ||
                (offer.getCategoryRestriction() == CategoryRestriction.CARS && vehicleType != VehicleType.CAR)) {
                throw new IllegalArgumentException("Coupon not applicable for this vehicle type");
            }
        }

        offer.setCurrentUsage(offer.getCurrentUsage() + 1);
        offerRepository.save(offer);

        if (offer.getDiscountType() == DiscountType.FLAT) {
            return offer.getDiscountValue();
        } else {
            return baseTariff.multiply(offer.getDiscountValue()).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        }
    }

    private OfferResponse mapToOfferResponse(Offer offer) {
        return new OfferResponse(
                offer.getId(),
                offer.getCode(),
                offer.getDiscountType().name(),
                offer.getDiscountValue(),
                offer.getMinDurationDays(),
                offer.getCategoryRestriction().name(),
                offer.getValidTill(),
                offer.getIsActive()
        );
    }
}
