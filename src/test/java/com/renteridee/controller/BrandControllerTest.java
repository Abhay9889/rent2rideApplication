package com.renteridee.controller;

import com.renteridee.dto.vehicle.BrandResponse;
import com.renteridee.exception.GlobalExceptionHandler;
import com.renteridee.service.BrandService;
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

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class BrandControllerTest {

    private MockMvc mockMvc;

    @Mock
    private BrandService brandService;

    @InjectMocks
    private BrandController brandController;

    private BrandResponse sampleBrand;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(brandController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        sampleBrand = new BrandResponse(
                "honda", "Honda", "BIKE", "https://cdn.renteridee.com/honda.png",
                "The Power of Dreams", "#E40521", "HONDARIDE", 3
        );
    }

    @Test
    @DisplayName("GET /api/v1/brands: Returns 200 OK with brands list")
    void getAllBrands_Returns200() throws Exception {
        when(brandService.getAllBrands()).thenReturn(List.of(sampleBrand));

        mockMvc.perform(get("/api/v1/brands")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Honda"))
                .andExpect(jsonPath("$[0].vehicleCount").value(3));
    }

    @Test
    @DisplayName("GET /api/v1/brands/{id}: Returns 200 OK with brand detail")
    void getBrandById_Returns200() throws Exception {
        when(brandService.getBrandById("honda")).thenReturn(sampleBrand);

        mockMvc.perform(get("/api/v1/brands/honda")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("honda"))
                .andExpect(jsonPath("$.defaultCoupon").value("HONDARIDE"));
    }
}
