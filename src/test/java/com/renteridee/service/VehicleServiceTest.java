package com.renteridee.service;

import com.renteridee.dto.vehicle.VehicleDetailResponse;
import com.renteridee.dto.vehicle.VehicleResponse;
import com.renteridee.entity.Brand;
import com.renteridee.entity.Vehicle;
import com.renteridee.enums.VehicleCategory;
import com.renteridee.enums.VehicleType;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class VehicleServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;

    @InjectMocks
    private VehicleService vehicleService;

    private UUID vehicleId;
    private Vehicle sampleVehicle;
    private Brand sampleBrand;

    @BeforeEach
    void setUp() {
        vehicleId = UUID.randomUUID();
        sampleBrand = Brand.builder()
                .id("honda")
                .name("Honda")
                .type(VehicleType.BIKE)
                .tagline("The Power of Dreams")
                .brandColor("#E40521")
                .defaultCoupon("HONDARIDE")
                .build();

        sampleVehicle = Vehicle.builder()
                .id(vehicleId)
                .brand(sampleBrand)
                .model("H'ness CB350 RS")
                .type(VehicleType.BIKE)
                .category(VehicleCategory.CRUISER)
                .pricePerDay(new BigDecimal("1499.00"))
                .isAvailable(true)
                .build();
    }

    @Test
    @DisplayName("getVehicles: Returns all available vehicles when no filters supplied")
    void getVehicles_NoFilter_ReturnsAllAvailable() {
        when(vehicleRepository.findAll(any(Specification.class))).thenReturn(List.of(sampleVehicle));

        List<VehicleResponse> list = vehicleService.getVehicles(null, null, null, null);

        assertNotNull(list);
        assertEquals(1, list.size());
        assertEquals("H'ness CB350 RS", list.get(0).model());
    }

    @Test
    @DisplayName("getVehicles: Correctly queries with type, brand, and category filters")
    void getVehicles_WithFilters_QueriesCorrectly() {
        when(vehicleRepository.findAll(any(Specification.class))).thenReturn(List.of(sampleVehicle));

        List<VehicleResponse> list = vehicleService.getVehicles("BIKE", "honda", "CRUISER", "cb350");

        assertNotNull(list);
        assertEquals(1, list.size());
        verify(vehicleRepository).findAll(any(Specification.class));
    }

    @Test
    @DisplayName("getVehicleById: Returns VehicleDetailResponse with brand metadata")
    void getVehicleById_Success() {
        when(vehicleRepository.findById(vehicleId)).thenReturn(Optional.of(sampleVehicle));

        VehicleDetailResponse detail = vehicleService.getVehicleById(vehicleId);

        assertNotNull(detail);
        assertEquals(vehicleId, detail.id());
        assertEquals("Honda", detail.brandName());
        assertEquals("The Power of Dreams", detail.brandTagline());
        assertEquals("HONDARIDE", detail.defaultCoupon());
    }

    @Test
    @DisplayName("getVehicleById: Non-existent vehicle throws ResourceNotFoundException")
    void getVehicleById_NotFound_ThrowsResourceNotFoundException() {
        UUID nonExistentId = UUID.randomUUID();
        when(vehicleRepository.findById(nonExistentId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> vehicleService.getVehicleById(nonExistentId));
    }
}
