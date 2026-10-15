package com.renteridee.controller;

import com.renteridee.dto.offer.OfferResponse;
import com.renteridee.dto.offer.ValidateCouponRequest;
import com.renteridee.dto.offer.ValidateCouponResponse;
import com.renteridee.service.OfferService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/offers")
@Tag(name="Offers")
@RequiredArgsConstructor
public class OfferController {

    private final OfferService offerService;

    @GetMapping({"", "/"})
    public ResponseEntity<List<OfferResponse>> getActiveOffers() {
        return ResponseEntity.ok(offerService.getActiveOffers());
    }

    @PostMapping("/validate")
    public ResponseEntity<ValidateCouponResponse> validateCoupon(@Valid @RequestBody ValidateCouponRequest req) {
        return ResponseEntity.ok(offerService.validateCoupon(req));
    }
}
