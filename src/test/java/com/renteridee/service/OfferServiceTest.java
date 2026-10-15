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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class OfferServiceTest {

    @Mock
    private OfferRepository offerRepository;

    @InjectMocks
    private OfferService offerService;

    private Offer flatOffer;
    private Offer percentageOffer;

    @BeforeEach
    void setUp() {
        flatOffer = Offer.builder()
                .id(UUID.randomUUID())
                .code("FIRST500")
                .discountType(DiscountType.FLAT)
                .discountValue(new BigDecimal("500.00"))
                .minDurationDays(2)
                .categoryRestriction(CategoryRestriction.ALL)
                .validTill(LocalDate.now().plusDays(30))
                .usageLimit(1000)
                .currentUsage(0)
                .isActive(true)
                .build();

        percentageOffer = Offer.builder()
                .id(UUID.randomUUID())
                .code("HONDARIDE")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("15.00"))
                .minDurationDays(1)
                .categoryRestriction(CategoryRestriction.BIKES)
                .validTill(LocalDate.now().plusDays(30))
                .usageLimit(500)
                .currentUsage(0)
                .isActive(true)
                .build();
    }

    @Test
    @DisplayName("getActiveOffers: Returns non-expired promotional offers")
    void getActiveOffers_ReturnsNonExpiredOffers() {
        when(offerRepository.findByIsActiveTrueAndValidTillAfter(any())).thenReturn(List.of(flatOffer, percentageOffer));

        List<OfferResponse> offers = offerService.getActiveOffers();

        assertEquals(2, offers.size());
        assertEquals("FIRST500", offers.get(0).code());
        assertEquals("HONDARIDE", offers.get(1).code());
    }

    @Test
    @DisplayName("calculateDiscount: Flat discount applies full discountValue")
    void calculateDiscount_FlatDiscount_Success() {
        when(offerRepository.findByCodeAndIsActiveTrue("FIRST500")).thenReturn(Optional.of(flatOffer));

        BigDecimal discount = offerService.calculateDiscount("FIRST500", new BigDecimal("3000.00"), 2, VehicleType.BIKE);

        assertEquals(new BigDecimal("500.00"), discount);
    }

    @Test
    @DisplayName("calculateDiscount: Percentage discount calculates correctly")
    void calculateDiscount_PercentageDiscount_Success() {
        when(offerRepository.findByCodeAndIsActiveTrue("HONDARIDE")).thenReturn(Optional.of(percentageOffer));

        // 15% of 2000.00 = 300.00
        BigDecimal discount = offerService.calculateDiscount("HONDARIDE", new BigDecimal("2000.00"), 1, VehicleType.BIKE);

        assertEquals(new BigDecimal("300.00"), discount);
    }

    @Test
    @DisplayName("calculateDiscount: Rejects car for bike-restricted coupon")
    void calculateDiscount_CategoryRestriction_BikeOnly_RejectsCar() {
        when(offerRepository.findByCodeAndIsActiveTrue("HONDARIDE")).thenReturn(Optional.of(percentageOffer));

        BigDecimal discount = offerService.calculateDiscount("HONDARIDE", new BigDecimal("2000.00"), 1, VehicleType.CAR);

        assertEquals(BigDecimal.ZERO, discount);
    }

    @Test
    @DisplayName("calculateDiscount: Returns zero if minimum duration not met")
    void calculateDiscount_MinDurationNotMet_ReturnsZero() {
        when(offerRepository.findByCodeAndIsActiveTrue("FIRST500")).thenReturn(Optional.of(flatOffer));

        BigDecimal discount = offerService.calculateDiscount("FIRST500", new BigDecimal("1500.00"), 1, VehicleType.BIKE);

        assertEquals(BigDecimal.ZERO, discount);
    }

    @Test
    @DisplayName("applyDiscount: Successfully increments coupon usage")
    void applyDiscount_IncrementsUsage() {
        when(offerRepository.findByCodeAndIsActiveTrue("FIRST500")).thenReturn(Optional.of(flatOffer));
        when(offerRepository.save(any(Offer.class))).thenAnswer(i -> i.getArgument(0));

        BigDecimal discount = offerService.applyDiscount("FIRST500", new BigDecimal("3000.00"), 2, VehicleType.BIKE);

        assertEquals(new BigDecimal("500.00"), discount);
        assertEquals(1, flatOffer.getCurrentUsage());
        verify(offerRepository).save(flatOffer);
    }

    @Test
    @DisplayName("validateCoupon: Returns valid response when coupon is eligible")
    void validateCoupon_Success() {
        when(offerRepository.findByCodeAndIsActiveTrue("FIRST500")).thenReturn(Optional.of(flatOffer));

        ValidateCouponRequest req = new ValidateCouponRequest(
                "FIRST500", UUID.randomUUID(), LocalDate.now(), LocalDate.now().plusDays(3)
        );

        ValidateCouponResponse res = offerService.validateCoupon(req);

        assertNotNull(res);
        assertTrue(res.valid());
        assertEquals("FIRST500", res.code());
    }
}
