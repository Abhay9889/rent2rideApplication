package com.renteridee.service;

import com.renteridee.dto.vehicle.BrandResponse;
import com.renteridee.entity.Brand;
import com.renteridee.enums.VehicleType;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.BrandRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BrandServiceTest {

    @Mock
    private BrandRepository brandRepository;

    @InjectMocks
    private BrandService brandService;

    @Test
    @DisplayName("getAllBrands: Returns list of brands with vehicle counts")
    void getAllBrands_ReturnsListWithVehicleCount() {
        Brand brand1 = Brand.builder()
                .id("honda")
                .name("Honda")
                .type(VehicleType.BIKE)
                .vehicles(Collections.emptyList())
                .build();

        Brand brand2 = Brand.builder()
                .id("mahindra")
                .name("Mahindra")
                .type(VehicleType.CAR)
                .vehicles(Collections.emptyList())
                .build();

        when(brandRepository.findAll()).thenReturn(List.of(brand1, brand2));

        List<BrandResponse> responses = brandService.getAllBrands();

        assertEquals(2, responses.size());
        assertEquals("honda", responses.get(0).id());
        assertEquals("mahindra", responses.get(1).id());
    }

    @Test
    @DisplayName("getBrandById: Existing slug returns BrandResponse")
    void getBrandById_Success() {
        Brand brand = Brand.builder()
                .id("honda")
                .name("Honda")
                .type(VehicleType.BIKE)
                .tagline("The Power of Dreams")
                .defaultCoupon("HONDARIDE")
                .vehicles(Collections.emptyList())
                .build();

        when(brandRepository.findById("honda")).thenReturn(Optional.of(brand));

        BrandResponse response = brandService.getBrandById("honda");

        assertNotNull(response);
        assertEquals("honda", response.id());
        assertEquals("Honda", response.name());
        assertEquals("HONDARIDE", response.defaultCoupon());
    }

    @Test
    @DisplayName("getBrandById: Non-existent brand throws ResourceNotFoundException")
    void getBrandById_NotFound_ThrowsResourceNotFoundException() {
        when(brandRepository.findById("invalid")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> brandService.getBrandById("invalid"));
    }
}
