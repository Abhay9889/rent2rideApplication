package com.renteridee.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.renteridee.dto.offer.OfferResponse;
import com.renteridee.dto.offer.ValidateCouponRequest;
import com.renteridee.dto.offer.ValidateCouponResponse;
import com.renteridee.exception.GlobalExceptionHandler;
import com.renteridee.service.OfferService;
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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class OfferControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Mock
    private OfferService offerService;

    @InjectMocks
    private OfferController offerController;

    private OfferResponse sampleOffer;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(offerController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        sampleOffer = new OfferResponse(
                UUID.randomUUID(), "FIRST500", "FLAT", new BigDecimal("500.00"),
                2, "ALL", LocalDate.now().plusDays(30), true
        );
    }

    @Test
    @DisplayName("GET /api/v1/offers: Returns 200 OK with list of active offers")
    void getActiveOffers_Returns200() throws Exception {
        when(offerService.getActiveOffers()).thenReturn(List.of(sampleOffer));

        mockMvc.perform(get("/api/v1/offers")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("FIRST500"));
    }

    @Test
    @DisplayName("POST /api/v1/offers/validate: Returns 200 OK with coupon validation status")
    void validateCoupon_Returns200() throws Exception {
        ValidateCouponRequest request = new ValidateCouponRequest(
                "FIRST500", UUID.randomUUID(), LocalDate.now(), LocalDate.now().plusDays(2)
        );

        ValidateCouponResponse response = new ValidateCouponResponse(
                true, "FIRST500", "FLAT", new BigDecimal("500.00"),
                new BigDecimal("500.00"), "Coupon valid"
        );

        when(offerService.validateCoupon(any(ValidateCouponRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/offers/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.code").value("FIRST500"));
    }
}
