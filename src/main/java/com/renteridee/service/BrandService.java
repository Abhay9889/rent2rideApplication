package com.renteridee.service;

import com.renteridee.dto.vehicle.BrandResponse;
import com.renteridee.entity.Brand;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.BrandRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BrandService {

    private final BrandRepository brandRepository;

    public List<BrandResponse> getAllBrands() {
        return brandRepository.findAll().stream()
                .map(this::mapToBrandResponse)
                .collect(Collectors.toList());
    }

    public BrandResponse getBrandById(String id) {
        Brand brand = brandRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Brand not found with id: " + id));
        return mapToBrandResponse(brand);
    }

    private BrandResponse mapToBrandResponse(Brand brand) {
        int vehicleCount = brand.getVehicles() != null ? brand.getVehicles().size() : 0;
        return new BrandResponse(
                brand.getId(),
                brand.getName(),
                brand.getType() != null ? brand.getType().name() : null,
                brand.getLogoUrl(),
                brand.getTagline(),
                brand.getBrandColor(),
                brand.getDefaultCoupon(),
                vehicleCount
        );
    }
}
