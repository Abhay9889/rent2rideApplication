package com.renteridee.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.renteridee.dto.payment.*;
import com.renteridee.exception.GlobalExceptionHandler;
import com.renteridee.service.PaymentService;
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
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class PaymentControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private PaymentService paymentService;

    @InjectMocks
    private PaymentController paymentController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(paymentController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/payments/upi/generate-qr: Returns 200 OK with UPI payload")
    void generateUpiQr_Returns200() throws Exception {
        UUID bookingId = UUID.randomUUID();
        UpiQrRequest request = new UpiQrRequest(bookingId, "UPI_QR", null);

        UpiQrResponse response = new UpiQrResponse(
                "RD-7482-UPI",
                "upi://pay?pa=renteridee@icici&pn=RenteRidee&am=3715.82&tr=RD-7482-UPI&cu=INR",
                "dummy-base64",
                new BigDecimal("3715.82"),
                "INITIATED",
                Map.of("gpay", "tez://upi/pay?pa=renteridee@icici",
                        "phonepe", "phonepe://pay?pa=renteridee@icici",
                        "paytm", "paytmmp://pay?pa=renteridee@icici")
        );

        when(paymentService.generateUpiQr(any(UpiQrRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/payments/upi/generate-qr")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionRef").value("RD-7482-UPI"))
                .andExpect(jsonPath("$.intentLinks.gpay").exists());
    }

    @Test
    @DisplayName("POST /api/v1/payments/upi/verify: Returns 200 OK with settlement status")
    void verifyPayment_Returns200() throws Exception {
        PaymentVerifyRequest request = new PaymentVerifyRequest("RD-7482-UPI", "NPCI-UTR-12345");

        PaymentVerifyResponse response = new PaymentVerifyResponse(
                "RD-7482-UPI", "SUCCESS", "NPCI-UTR-12345", "RD-2026-X8219",
                new BigDecimal("3715.82"), LocalDateTime.now()
        );

        when(paymentService.verifyPayment(any(PaymentVerifyRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/payments/upi/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.npciTxnId").value("NPCI-UTR-12345"));
    }

    @Test
    @DisplayName("POST /api/v1/payments/webhook: Processes payment callback returns 200 OK")
    void handleWebhook_Returns200() throws Exception {
        WebhookPayload payload = new WebhookPayload();
        payload.setTransactionRef("RD-7482-UPI");
        payload.setStatus("SUCCESS");
        payload.setNpciTxnId("NPCI-UTR-12345");

        doNothing().when(paymentService).handleWebhook(any(WebhookPayload.class), anyString());

        mockMvc.perform(post("/api/v1/payments/webhook")
                        .header("X-Webhook-Signature", "hmac-signature-value")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/v1/payments/receipt/{ref}: Returns 200 OK with tax invoice")
    void getReceipt_Returns200() throws Exception {
        PaymentReceiptResponse receipt = new PaymentReceiptResponse(
                "RD-7482-UPI", "RD-2026-X8219", "Rider One", "rider@renteridee.com",
                "H'ness CB350 RS", "Honda", new BigDecimal("3715.82"), new BigDecimal("566.82"),
                "UPI_QR", "NPCI-UTR-12345", "SUCCESS", LocalDateTime.now(), "Tax Invoice"
        );

        when(paymentService.getReceipt("RD-7482-UPI")).thenReturn(receipt);

        mockMvc.perform(get("/api/v1/payments/receipt/RD-7482-UPI"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionRef").value("RD-7482-UPI"))
                .andExpect(jsonPath("$.riderName").value("Rider One"));
    }
}
