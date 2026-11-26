package com.renteridee.controller;

import com.renteridee.dto.vehicle.ColorSwatch;
import com.renteridee.dto.vehicle.VehicleDetailResponse;
import com.renteridee.dto.vehicle.VehicleResponse;
import com.renteridee.exception.GlobalExceptionHandler;
import com.renteridee.service.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class VehicleControllerTest {

    private MockMvc mockMvc;

    @Mock
    private VehicleService vehicleService;

    @InjectMocks
    private VehicleController vehicleController;

    private UUID vehicleId;
    private VehicleResponse sampleResponse;
    private VehicleDetailResponse sampleDetail;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(vehicleController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        vehicleId = UUID.randomUUID();
        
        // FIXED: Added 3 trailing null String arguments to match the 21-parameter record
        sampleResponse = new VehicleResponse(
                vehicleId, "honda", "Honda", "https://cdn.renteridee.com/honda.png",
                "H'ness CB350 RS", "BIKE", "CRUISER", "348 cc", "Manual", 2,
                new BigDecimal("1499.00"), new BigDecimal("250.00"),
                "https://cdn.renteridee.com/bike.png", true, 1, "LPU", true,
                List.of(new ColorSwatch("Precious Red Metallic", "#8B0000")),
                null, null, null // <-- ADDED THESE 3
        );

        // FIXED: Added 3 trailing null String arguments to match the 24-parameter record
        sampleDetail = new VehicleDetailResponse(
                vehicleId, "honda", "Honda", "https://cdn.renteridee.com/honda.png",
                "H'ness CB350 RS", "BIKE", "CRUISER", "348 cc", "Manual", 2,
                new BigDecimal("1499.00"), new BigDecimal("250.00"),
                "https://cdn.renteridee.com/bike.png", true, 1, "LPU", true,
                List.of(new ColorSwatch("Precious Red Metallic", "#8B0000")),
                "The Power of Dreams", "#E40521", "HONDARIDE",
                null, null, null // <-- ADDED THESE 3
        );
    }

    @Test
    @DisplayName("GET /api/v1/vehicles: Returns 200 OK with vehicle list")
    void getAllVehicles_Returns200() throws Exception {
        when(vehicleService.getVehicles(null, null, null, null)).thenReturn(List.of(sampleResponse));

        mockMvc.perform(get("/api/v1/vehicles")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].model").value("H'ness CB350 RS"));
    }

    @Test
    @DisplayName("GET /api/v1/vehicles?type=BIKE&brand=honda: Returns 200 OK with filtered list")
    void getVehiclesFiltered_Returns200() throws Exception {
        when(vehicleService.getVehicles("BIKE", "honda", null, null)).thenReturn(List.of(sampleResponse));

        mockMvc.perform(get("/api/v1/vehicles")
                        .param("type", "BIKE")
                        .param("brand", "honda")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/vehicles/{id}: Valid UUID returns 200 OK with VehicleDetailResponse")
    void getVehicleById_Returns200() throws Exception {
        when(vehicleService.getVehicleById(vehicleId)).thenReturn(sampleDetail);

        mockMvc.perform(get("/api/v1/vehicles/" + vehicleId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model").value("H'ness CB350 RS"))
                .andExpect(jsonPath("$.brandTagline").value("The Power of Dreams"));
    }
}
