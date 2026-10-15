package com.renteridee.repository;

import com.renteridee.entity.Vehicle;
import com.renteridee.enums.VehicleCategory;
import com.renteridee.enums.VehicleType;
import org.springframework.data.jpa.domain.Specification;

public class VehicleSpecification {

    public static Specification<Vehicle> hasType(VehicleType type) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("type"), type);
    }

    public static Specification<Vehicle> hasBrand(String brandId) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("brand").get("id"), brandId);
    }

    public static Specification<Vehicle> hasCategory(VehicleCategory category) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("category"), category);
    }

    public static Specification<Vehicle> isAvailable() {
        return (root, query, criteriaBuilder) -> criteriaBuilder.isTrue(root.get("isAvailable"));
    }

    public static Specification<Vehicle> searchByModelOrBrand(String search) {
        return (root, query, criteriaBuilder) -> {
            String likePattern = "%" + search.toLowerCase() + "%";
            return criteriaBuilder.or(
                    criteriaBuilder.like(criteriaBuilder.lower(root.get("model")), likePattern),
                    criteriaBuilder.like(criteriaBuilder.lower(root.get("brand").get("name")), likePattern)
            );
        };
    }
}
