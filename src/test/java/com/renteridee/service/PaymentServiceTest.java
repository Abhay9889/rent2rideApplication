package com.renteridee.service;

import com.renteridee.dto.payment.*;
import com.renteridee.entity.Booking;
import com.renteridee.entity.Brand;
import com.renteridee.entity.PaymentTransaction;
import com.renteridee.entity.User;
import com.renteridee.entity.Vehicle;
import com.renteridee.enums.BookingStatus;
import com.renteridee.enums.PaymentMethod;
import com.renteridee.enums.PaymentStatus;
import com.renteridee.exception.PaymentException;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.BookingRepository;
import com.renteridee.repository.PaymentTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class PaymentServiceTest {

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private BookingRepository bookingRepository;

    @InjectMocks
    private PaymentService paymentService;

    private UUID bookingId;
    private Booking sampleBooking;
    private User sampleUser;
    private Vehicle sampleVehicle;

    @BeforeEach
    void setUp() {
        bookingId = UUID.randomUUID();

        sampleUser = User.builder()
                .id(UUID.randomUUID())
                .fullName("Rider One")
                .email("rider@renteridee.com")
                .build();

        Brand brand = Brand.builder().id("honda").name("Honda").build();
        sampleVehicle = Vehicle.builder()
                .id(UUID.randomUUID())
                .brand(brand)
                .model("H'ness CB350 RS")
                .build();

        sampleBooking = Booking.builder()
                .id(bookingId)
                .bookingReference("RD-2026-X8219")
                .user(sampleUser)
                .vehicle(sampleVehicle)
                .totalAmount(new BigDecimal("3715.82"))
                .gstAmount(new BigDecimal("566.82"))
                .status(BookingStatus.PENDING_PAYMENT)
                .build();
    }

    @Test
    @DisplayName("generateUpiQr: Generates NPCI-compliant payload and deep links")
    void generateUpiQr_Success() {
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(sampleBooking));
        when(paymentTransactionRepository.save(any(PaymentTransaction.class))).thenAnswer(i -> i.getArgument(0));

        UpiQrRequest req = new UpiQrRequest(bookingId, "UPI_QR", null);
        UpiQrResponse res = paymentService.generateUpiQr(req);

        assertNotNull(res);
        assertNotNull(res.transactionRef());
        assertTrue(res.transactionRef().startsWith("RD-"));
        assertTrue(res.qrPayload().startsWith("upi://pay?pa=success@razorpay"));
        assertTrue(res.intentLinks().containsKey("gpay"));
        assertTrue(res.intentLinks().containsKey("phonepe"));
        assertTrue(res.intentLinks().containsKey("paytm"));
        assertTrue(res.intentLinks().get("gpay").startsWith("tez://upi/"));
    }

    @Test
    @DisplayName("generateUpiQr: Non-pending booking throws PaymentException")
    void generateUpiQr_InvalidBookingStatus_ThrowsPaymentException() {
        sampleBooking.setStatus(BookingStatus.CONFIRMED);
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(sampleBooking));

        UpiQrRequest req = new UpiQrRequest(bookingId, "UPI_QR", null);
        assertThrows(PaymentException.class, () -> paymentService.generateUpiQr(req));
    }

    @Test
    @DisplayName("verifyPayment: Successful settlement flips transaction and booking to CONFIRMED")
    void verifyPayment_SuccessWithNpciTxnId() {
        String txRef = "RD-7482-UPI";
        PaymentTransaction pt = PaymentTransaction.builder()
                .id(UUID.randomUUID())
                .transactionRef(txRef)
                .booking(sampleBooking)
                .amount(new BigDecimal("3715.82"))
                .status(PaymentStatus.INITIATED)
                .build();

        when(paymentTransactionRepository.findByTransactionRef(txRef)).thenReturn(Optional.of(pt));
        when(paymentTransactionRepository.save(any(PaymentTransaction.class))).thenReturn(pt);

        PaymentVerifyRequest req = new PaymentVerifyRequest(txRef, "NPCI-UTR-999888");
        PaymentVerifyResponse res = paymentService.verifyPayment(req);

        assertNotNull(res);
        assertEquals(PaymentStatus.SUCCESS.name(), res.status());
        assertEquals("NPCI-UTR-999888", res.npciTxnId());
        assertEquals(BookingStatus.CONFIRMED, sampleBooking.getStatus());
        verify(bookingRepository).save(sampleBooking);
    }

    @Test
    @DisplayName("handleWebhook: Successful PSP notification confirms booking")
    void handleWebhook_Success() {
        String txRef = "RD-7482-UPI";
        PaymentTransaction pt = PaymentTransaction.builder()
                .id(UUID.randomUUID())
                .transactionRef(txRef)
                .booking(sampleBooking)
                .status(PaymentStatus.INITIATED)
                .build();

        when(paymentTransactionRepository.findByTransactionRef(txRef)).thenReturn(Optional.of(pt));

        WebhookPayload payload = new WebhookPayload();
        payload.setTransactionRef(txRef);
        payload.setStatus("SUCCESS");
        payload.setNpciTxnId("UTR-12345");

        paymentService.handleWebhook(payload, "signature");

        assertEquals(PaymentStatus.SUCCESS, pt.getStatus());
        assertEquals(BookingStatus.CONFIRMED, sampleBooking.getStatus());
        verify(bookingRepository).save(sampleBooking);
    }

    @Test
    @DisplayName("handleWebhook: Already successful transaction returns idempotently")
    void handleWebhook_AlreadySuccess_IdempotentReturn() {
        String txRef = "RD-7482-UPI";
        PaymentTransaction pt = PaymentTransaction.builder()
                .id(UUID.randomUUID())
                .transactionRef(txRef)
                .booking(sampleBooking)
                .status(PaymentStatus.SUCCESS)
                .build();

        when(paymentTransactionRepository.findByTransactionRef(txRef)).thenReturn(Optional.of(pt));

        WebhookPayload payload = new WebhookPayload();
        payload.setTransactionRef(txRef);
        payload.setStatus("SUCCESS");

        paymentService.handleWebhook(payload, "signature");

        verify(bookingRepository, never()).save(any());
    }

    @Test
    @DisplayName("handleRazorpayWebhook: Rejects the call while the webhook secret is not configured")
    void handleRazorpayWebhook_NoSecret_Throws() {
        // webhookSecret stays null (no RAZORPAY_WEBHOOK_SECRET configured yet)
        assertThrows(PaymentException.class,
                () -> paymentService.handleRazorpayWebhook("{\"event\":\"payment.captured\"}", "sig"));
        verify(paymentTransactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("handleRazorpayWebhook: Valid signature on payment.captured confirms the booking")
    void handleRazorpayWebhook_ValidSignature_ConfirmsBooking() throws Exception {
        org.springframework.test.util.ReflectionTestUtils.setField(paymentService, "webhookSecret", "whsec_test_123");

        String txRef = "RD-7482-RZP";
        PaymentTransaction pt = PaymentTransaction.builder()
                .id(UUID.randomUUID())
                .transactionRef(txRef)
                .booking(sampleBooking)
                .qrPayload("order_ABC123")
                .status(PaymentStatus.INITIATED)
                .build();
        when(paymentTransactionRepository.findByQrPayload("order_ABC123")).thenReturn(Optional.of(pt));

        String rawBody = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":"
                + "{\"id\":\"pay_XYZ\",\"order_id\":\"order_ABC123\"}}}}";
        // HMAC-SHA256(rawBody, secret) hex — computed like Razorpay does
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec("whsec_test_123".getBytes(), "HmacSHA256"));
        StringBuilder hex = new StringBuilder();
        for (byte b : mac.doFinal(rawBody.getBytes())) hex.append(String.format("%02x", b));

        var res = paymentService.handleRazorpayWebhook(rawBody, hex.toString());

        assertEquals("ok", res.get("status"));
        assertEquals(PaymentStatus.SUCCESS, pt.getStatus());
        assertEquals("pay_XYZ", pt.getNpciTxnId());
        assertEquals(BookingStatus.CONFIRMED, sampleBooking.getStatus());
    }

    @Test
    @DisplayName("handleRazorpayWebhook: Wrong signature is rejected")
    void handleRazorpayWebhook_BadSignature_Throws() {
        org.springframework.test.util.ReflectionTestUtils.setField(paymentService, "webhookSecret", "whsec_test_123");
        assertThrows(PaymentException.class,
                () -> paymentService.handleRazorpayWebhook("{\"event\":\"payment.captured\"}", "deadbeef"));
    }

    @Test
    @DisplayName("getReceipt: Returns structured tax invoice and settlement receipt")
    void getReceipt_Success() {
        String txRef = "RD-7482-UPI";
        PaymentTransaction pt = PaymentTransaction.builder()
                .id(UUID.randomUUID())
                .transactionRef(txRef)
                .booking(sampleBooking)
                .paymentMethod(PaymentMethod.UPI_QR)
                .amount(new BigDecimal("3715.82"))
                .npciTxnId("UTR-12345")
                .status(PaymentStatus.SUCCESS)
                .settledAt(LocalDateTime.now())
                .build();

        when(paymentTransactionRepository.findByTransactionRef(txRef)).thenReturn(Optional.of(pt));

        PaymentReceiptResponse receipt = paymentService.getReceipt(txRef);

        assertNotNull(receipt);
        assertEquals(txRef, receipt.transactionRef());
        assertEquals("Rider One", receipt.riderName());
        assertEquals("H'ness CB350 RS", receipt.vehicleModel());
        assertEquals(new BigDecimal("3715.82"), receipt.amount());
    }
}
