package com.renteridee.service;

import com.renteridee.dto.vehicle.ColorSwatch;
import com.renteridee.dto.vehicle.VehicleDetailResponse;
import com.renteridee.dto.vehicle.VehicleResponse;
import com.renteridee.entity.Vehicle;
import com.renteridee.enums.VehicleCategory;
import com.renteridee.enums.VehicleType;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.VehicleRepository;
import com.renteridee.repository.VehicleSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VehicleService {

    private final VehicleRepository vehicleRepository;

    /**
     * Full catalog including owner-flagged unavailable / out-of-stock vehicles:
     * the website shows them greyed out with an "Unavailable" badge instead of
     * hiding them, per the LPU portal requirement.
     */
    public List<VehicleResponse> getVehicles(String type, String brand, String category, String search) {
        Specification<Vehicle> spec = Specification.where(null);

        if (type != null && !type.isBlank()) {
            spec = spec.and(VehicleSpecification.hasType(VehicleType.valueOf(type.toUpperCase())));
        }
        if (brand != null && !brand.isBlank()) {
            spec = spec.and(VehicleSpecification.hasBrand(brand));
        }
        if (category != null && !category.isBlank()) {
            spec = spec.and(VehicleSpecification.hasCategory(VehicleCategory.valueOf(category.toUpperCase())));
        }
        if (search != null && !search.isBlank()) {
            spec = spec.and(VehicleSpecification.searchByModelOrBrand(search));
        }

        return vehicleRepository.findAll(spec).stream()
                .map(this::mapToVehicleResponse)
                .collect(Collectors.toList());
    }

    public VehicleDetailResponse getVehicleById(UUID id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + id));
        return mapToVehicleDetailResponse(vehicle);
    }

    /** A vehicle is bookable only when the owner keeps it available AND in stock. */
    private boolean isBookable(Vehicle v) {
        boolean available = !Boolean.FALSE.equals(v.getIsAvailable());
        int stock = v.getStockCount() != null ? v.getStockCount() : 1;
        return available && stock > 0;
    }

    private VehicleResponse mapToVehicleResponse(Vehicle v) {
        List<ColorSwatch> colors = v.getColors() != null ? v.getColors().stream()
                .map(c -> new ColorSwatch(c.getColorName(), c.getHexCode()))
                .collect(Collectors.toList()) : List.of();

        return new VehicleResponse(
                v.getId(),
                v.getBrand() != null ? v.getBrand().getId() : null,
                v.getBrand() != null ? v.getBrand().getName() : null,
                v.getBrand() != null ? v.getBrand().getLogoUrl() : null,
                v.getModel(),
                v.getType() != null ? v.getType().name() : null,
                v.getCategory() != null ? v.getCategory().name() : null,
                v.getEngineCapacity(),
                v.getTransmission(),
                v.getSeats(),
                v.getPricePerDay(),
                v.getPricePerHour(),
                v.getImageUrl(),
                !Boolean.FALSE.equals(v.getIsAvailable()),
                v.getStockCount() != null ? v.getStockCount() : 1,
                v.getLocation() != null ? v.getLocation() : "LPU",
                isBookable(v),
                colors,
                v.getDescription(),
                v.getFuelType(),
                v.getMileage()
        );
    }

    private VehicleDetailResponse mapToVehicleDetailResponse(Vehicle v) {
        List<ColorSwatch> colors = v.getColors() != null ? v.getColors().stream()
                .map(c -> new ColorSwatch(c.getColorName(), c.getHexCode()))
                .collect(Collectors.toList()) : List.of();

        return new VehicleDetailResponse(
                v.getId(),
                v.getBrand() != null ? v.getBrand().getId() : null,
                v.getBrand() != null ? v.getBrand().getName() : null,
                v.getBrand() != null ? v.getBrand().getLogoUrl() : null,
                v.getModel(),
                v.getType() != null ? v.getType().name() : null,
                v.getCategory() != null ? v.getCategory().name() : null,
                v.getEngineCapacity(),
                v.getTransmission(),
                v.getSeats(),
                v.getPricePerDay(),
                v.getPricePerHour(),
                v.getImageUrl(),
                !Boolean.FALSE.equals(v.getIsAvailable()),
                v.getStockCount() != null ? v.getStockCount() : 1,
                v.getLocation() != null ? v.getLocation() : "LPU",
                isBookable(v),
                colors,
                v.getBrand() != null ? v.getBrand().getTagline() : null,
                v.getBrand() != null ? v.getBrand().getBrandColor() : null,
                v.getBrand() != null ? v.getBrand().getDefaultCoupon() : null,
                v.getDescription(),
                v.getFuelType(),
                v.getMileage()
        );
    }
}
