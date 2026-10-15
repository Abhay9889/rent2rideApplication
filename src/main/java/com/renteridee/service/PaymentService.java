package com.renteridee.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.renteridee.dto.payment.*;
import com.renteridee.entity.Booking;
import com.renteridee.entity.PaymentTransaction;
import com.renteridee.enums.BookingStatus;
import com.renteridee.enums.PaymentMethod;
import com.renteridee.enums.PaymentStatus;
import com.renteridee.exception.PaymentException;
import com.renteridee.exception.ResourceNotFoundException;
import com.renteridee.repository.BookingRepository;
import com.renteridee.repository.PaymentTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PaymentService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final BookingRepository bookingRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();


    @Value("${razorpay.key.id:}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret:}")
    private String razorpayKeySecret;


    @Value("${payments.upi.payee-vpa:success@razorpay}")
    private String upiPayeeVpa = "success@razorpay";

    @Value("${payments.test-mode:false}")
    private boolean testMode = true;

    /** Razorpay webhook signing secret from the dashboard (Webhooks -> Secret). */
    @Value("${razorpay.webhook.secret:rzp_webhook_placeholder}")
    private String webhookSecret;

    @Transactional(readOnly = true)
    public List<PaymentHistoryResponse> getPaymentHistory(UUID userId) {
        return paymentTransactionRepository.findByBooking_User_IdOrderByCreatedAtDesc(userId).stream()
                .map(pt -> new PaymentHistoryResponse(
                        pt.getId(), pt.getTransactionRef(),
                        pt.getBooking() != null ? pt.getBooking().getId() : null,
                        pt.getBooking() != null ? pt.getBooking().getBookingReference() : null,
                        pt.getPaymentMethod() != null ? pt.getPaymentMethod().name() : "UNKNOWN",
                        pt.getAmount(), pt.getStatus() != null ? pt.getStatus().name() : "UNKNOWN",
                        pt.getCreatedAt(), pt.getSettledAt()))
                .toList();
    }

    /**
     * Public, non-sensitive payment settings the checkout UI needs: whether the
     * sandbox "simulate/settle" helpers may be shown, the configured UPI payee
     * VPA, and whether real Razorpay keys are present.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getPaymentsConfig() {
        boolean razorpayConfigured = razorpayKeyId != null && !razorpayKeyId.contains("placeholder")
                && razorpayKeySecret != null && !razorpayKeySecret.contains("placeholder");
        Map<String, Object> config = new HashMap<>();
        config.put("testMode", testMode);
        config.put("upiPayeeVpa", upiPayeeVpa);
        config.put("razorpayEnabled", razorpayConfigured);
        return config;
    }

    public UpiQrResponse generateUpiQr(UpiQrRequest req) {
        Booking booking = bookingRepository.findById(req.bookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
                
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new PaymentException("Booking is not in pending payment state");
        }
        
        String transactionRef = "RD-" + (int)(Math.random() * 9000 + 1000) + "-UPI";
        
        String upiPayload = String.format("upi://pay?pa=%s&pn=RenteRidee&am=%s&tr=%s&tn=Booking+%s&cu=INR",
                upiPayeeVpa, booking.getTotalAmount(), transactionRef, booking.getBookingReference());
                
        Map<String, String> intentLinks = new HashMap<>();
        intentLinks.put("gpay", upiPayload.replace("upi://", "tez://upi/"));
        intentLinks.put("phonepe", upiPayload.replace("upi://", "phonepe://"));
        intentLinks.put("paytm", upiPayload.replace("upi://", "paytmmp://"));
        intentLinks.put("bhim", upiPayload);
        
        PaymentMethod method;
        try {
            method = PaymentMethod.valueOf(req.paymentMethod().toUpperCase());
        } catch (Exception e) {
            String m = req.paymentMethod().toUpperCase();
            if (m.contains("GPAY")) method = PaymentMethod.UPI_INTENT_GPAY;
            else if (m.contains("PHONEPE")) method = PaymentMethod.UPI_INTENT_PHONEPE;
            else if (m.contains("PAYTM")) method = PaymentMethod.UPI_INTENT_PAYTM;
            else if (m.contains("VPA") || m.contains("COLLECT") || m.contains("ID")) method = PaymentMethod.UPI_VPA;
            else method = PaymentMethod.UPI_QR;
        }

        PaymentTransaction pt = new PaymentTransaction();
        pt.setTransactionRef(transactionRef);
        pt.setBooking(booking);
        pt.setPaymentMethod(method);
        pt.setAmount(booking.getTotalAmount());
        pt.setCurrency("INR");
        pt.setUpiVpa(req.upiVpa());
        pt.setStatus(PaymentStatus.INITIATED);
        pt.setQrPayload(upiPayload);
        pt.setCreatedAt(LocalDateTime.now());
        
        paymentTransactionRepository.save(pt);
        
        return new UpiQrResponse(transactionRef, upiPayload, "dummy-base64", booking.getTotalAmount(), pt.getStatus().name(), intentLinks);
    }

    public RazorpayOrderResponse createRazorpayOrder(RazorpayOrderRequest req) {
        Booking booking = bookingRepository.findById(req.bookingId())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        BigDecimal amount = booking.getTotalAmount();
        long amountInPaise = amount.multiply(new BigDecimal(100)).longValue();
        String bookingRef = booking.getBookingReference();
        String transactionRef = "RD-" + System.currentTimeMillis() + "-RZP";

        String orderId = null;

        // Try calling Razorpay official API if valid credentials are provided
        if (razorpayKeyId != null && !razorpayKeyId.contains("placeholder") &&
            razorpayKeySecret != null && !razorpayKeySecret.contains("placeholder")) {
            try {
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .build();

                String authHeader = "Basic " + Base64.getEncoder().encodeToString(
                        (razorpayKeyId + ":" + razorpayKeySecret).getBytes(StandardCharsets.UTF_8)
                );

                Map<String, Object> bodyMap = new HashMap<>();
                bodyMap.put("amount", amountInPaise);
                bodyMap.put("currency", "INR");
                bodyMap.put("receipt", bookingRef);
                Map<String, String> notes = new HashMap<>();
                notes.put("bookingId", booking.getId().toString());
                notes.put("vehicle", booking.getVehicle() != null ? booking.getVehicle().getModel() : "Vehicle");
                bodyMap.put("notes", notes);

                String requestBody = objectMapper.writeValueAsString(bodyMap);

                HttpRequest httpRequest = HttpRequest.newBuilder()
                        .uri(URI.create("https://api.razorpay.com/v1/orders"))
                        .header("Authorization", authHeader)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                        .build();

                HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200 || response.statusCode() == 201) {
                    JsonNode node = objectMapper.readTree(response.body());
                    if (node.has("id")) {
                        orderId = node.get("id").asText();
                    }
                } else {
                    log.warn("Razorpay API returned status: {}, body: {}", response.statusCode(), response.body());
                }
            } catch (Exception e) {
                log.warn("Failed to create remote Razorpay order, using sandbox order: {}", e.getMessage());
            }
        }

        // Fallback or sandbox Order ID
        if (orderId == null || orderId.isBlank()) {
            orderId = "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        }

        PaymentTransaction pt = new PaymentTransaction();
        pt.setTransactionRef(transactionRef);
        pt.setBooking(booking);
        pt.setPaymentMethod(PaymentMethod.RAZORPAY);
        pt.setAmount(amount);
        pt.setCurrency("INR");
        pt.setStatus(PaymentStatus.INITIATED);
        pt.setQrPayload(orderId);
        pt.setCreatedAt(LocalDateTime.now());
        paymentTransactionRepository.save(pt);

        String customerName = booking.getUser() != null ? booking.getUser().getFullName() : "";
        String customerEmail = booking.getUser() != null ? booking.getUser().getEmail() : "";
        String customerPhone = (booking.getUser() != null && booking.getUser().getPhone() != null)
                ? booking.getUser().getPhone() : "";

        return new RazorpayOrderResponse(
                orderId,
                razorpayKeyId,
                amount,
                amountInPaise,
                "INR",
                bookingRef,
                transactionRef,
                customerName,
                customerEmail,
                customerPhone
        );
    }

    public PaymentVerifyResponse verifyRazorpayPayment(RazorpayVerifyRequest req) {
        PaymentTransaction pt = null;
        if (req.transactionRef() != null && !req.transactionRef().isBlank()) {
            pt = paymentTransactionRepository.findByTransactionRef(req.transactionRef()).orElse(null);
        }
        if (pt == null && req.razorpayOrderId() != null) {
            pt = paymentTransactionRepository.findByQrPayload(req.razorpayOrderId()).orElse(null);
        }
        if (pt == null) {
            pt = paymentTransactionRepository.findAll().stream()
                    .filter(t -> req.razorpayOrderId().equals(t.getQrPayload()))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Transaction not found for order: " + req.razorpayOrderId()));
        }

        // Only permit synthetic verification when explicit test mode is enabled.
        boolean simulatedSignature = req.razorpaySignature() != null && req.razorpaySignature().startsWith("sim_");
        boolean signatureValid = testMode && simulatedSignature;
        if (!simulatedSignature && razorpayKeySecret != null && !razorpayKeySecret.contains("placeholder")) {
            try {
                String payload = req.razorpayOrderId() + "|" + req.razorpayPaymentId();
                Mac mac = Mac.getInstance("HmacSHA256");
                SecretKeySpec secretKeySpec = new SecretKeySpec(razorpayKeySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
                mac.init(secretKeySpec);
                byte[] hash = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
                StringBuilder hexString = new StringBuilder();
                for (byte b : hash) {
                    String hex = Integer.toHexString(0xff & b);
                    if (hex.length() == 1) hexString.append('0');
                    hexString.append(hex);
                }
                signatureValid = hexString.toString().equalsIgnoreCase(req.razorpaySignature());
            } catch (Exception e) {
                log.error("Signature verification error: {}", e.getMessage());
                signatureValid = false;
            }
        }
        if (!simulatedSignature && (razorpayKeySecret == null || razorpayKeySecret.contains("placeholder"))) {
            signatureValid = false;
        }

        if (!signatureValid) {
            pt.setStatus(PaymentStatus.FAILED);
            paymentTransactionRepository.save(pt);
            throw new PaymentException("Razorpay payment signature verification failed");
        }

        pt.setStatus(PaymentStatus.SUCCESS);
        pt.setNpciTxnId(req.razorpayPaymentId());
        pt.setSettledAt(LocalDateTime.now());
        paymentTransactionRepository.save(pt);

        Booking booking = pt.getBooking();
        if (booking != null) {
            booking.setStatus(BookingStatus.CONFIRMED);
            bookingRepository.save(booking);
        }

        return new PaymentVerifyResponse(
                pt.getTransactionRef(),
                pt.getStatus().name(),
                pt.getNpciTxnId(),
                booking != null ? booking.getBookingReference() : "",
                pt.getAmount(),
                pt.getSettledAt()
        );
    }

    public PaymentStatusResponse getTransactionStatus(String transactionRef) {
        PaymentTransaction pt = paymentTransactionRepository.findByTransactionRef(transactionRef)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));
        Booking b = pt.getBooking();
        return new PaymentStatusResponse(
                pt.getTransactionRef(),
                pt.getStatus().name(),
                pt.getAmount(),
                pt.getNpciTxnId(),
                pt.getSettledAt(),
                b != null ? b.getId() : null,
                b != null ? b.getBookingReference() : null,
                b != null ? b.getStatus().name() : null
        );
    }

    public PaymentVerifyResponse simulateSuccess(String transactionRef) {
        if (!testMode) throw new PaymentException("Sandbox settlements are disabled");
        PaymentTransaction pt = paymentTransactionRepository.findByTransactionRef(transactionRef)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));
        
        pt.setStatus(PaymentStatus.SUCCESS);
        pt.setNpciTxnId("NPCI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        pt.setSettledAt(LocalDateTime.now());
        
        Booking booking = pt.getBooking();
        if (booking != null) {
            booking.setStatus(BookingStatus.CONFIRMED);
            bookingRepository.save(booking);
        }
        paymentTransactionRepository.save(pt);

        return new PaymentVerifyResponse(
                pt.getTransactionRef(),
                pt.getStatus().name(),
                pt.getNpciTxnId(),
                booking != null ? booking.getBookingReference() : "",
                pt.getAmount(),
                pt.getSettledAt()
        );
    }

    public PaymentVerifyResponse verifyPayment(PaymentVerifyRequest req) {
        if (!testMode) throw new PaymentException("Manual payment verification is available in test mode only");
        PaymentTransaction pt = paymentTransactionRepository.findByTransactionRef(req.transactionRef())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));
                
        if (req.npciTxnId() != null && !req.npciTxnId().isBlank()) {
            pt.setStatus(PaymentStatus.SUCCESS);
            pt.setNpciTxnId(req.npciTxnId());
            pt.setSettledAt(LocalDateTime.now());
            
            Booking booking = pt.getBooking();
            if (booking != null) {
                booking.setStatus(BookingStatus.CONFIRMED);
                bookingRepository.save(booking);
            }
        }
        
        paymentTransactionRepository.save(pt);
        
        return new PaymentVerifyResponse(
                pt.getTransactionRef(),
                pt.getStatus().name(),
                pt.getNpciTxnId(),
                pt.getBooking() != null ? pt.getBooking().getBookingReference() : "",
                pt.getAmount(),
                pt.getSettledAt()
        );
    }

    public void handleWebhook(WebhookPayload payload, String signatureHeader) {
        PaymentTransaction pt = paymentTransactionRepository.findByTransactionRef(payload.getTransactionRef())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));

        if (pt.getStatus() == PaymentStatus.SUCCESS) {
            return; // Idempotency
        }

        pt.setStatus(PaymentStatus.valueOf(payload.getStatus()));
        pt.setNpciTxnId(payload.getNpciTxnId());
        pt.setWebhookPayload(payload.getRawPayload() != null ? payload.getRawPayload().toString() : "{}");

        if (pt.getStatus() == PaymentStatus.SUCCESS) {
            pt.setSettledAt(LocalDateTime.now());
            Booking booking = pt.getBooking();
            if (booking != null) {
                booking.setStatus(BookingStatus.CONFIRMED);
                bookingRepository.save(booking);
            }
        } else if (pt.getStatus() == PaymentStatus.FAILED) {
            Booking booking = pt.getBooking();
            if (booking != null) {
                booking.setStatus(BookingStatus.PENDING_PAYMENT);
                bookingRepository.save(booking);
            }
        }

        paymentTransactionRepository.save(pt);
    }

    /**
     * Official Razorpay webhook receiver: verifies the X-Razorpay-Signature
     * HMAC-SHA256 of the raw body against razorpay.webhook.secret, then marks
     * the matching transaction SUCCESS / FAILED from the event payload.
     */
    public Map<String, String> handleRazorpayWebhook(String rawBody, String signatureHeader) {
        if (rawBody == null || rawBody.isBlank()) {
            throw new PaymentException("Empty webhook payload");
        }

        boolean secretConfigured = webhookSecret != null && !webhookSecret.isBlank()
                && !webhookSecret.contains("placeholder");
        if (!secretConfigured) {
            // Unsigned webhooks would let anyone mark a booking paid. Until the
            // real dashboard secret is configured (needs the live HTTPS URL),
            // the endpoint stays closed and checkout relies on client-side
            // signature verification (/payments/razorpay/verify).
            log.warn("Razorpay webhook rejected: RAZORPAY_WEBHOOK_SECRET is not configured yet");
            throw new PaymentException("Webhook is not enabled: set RAZORPAY_WEBHOOK_SECRET after registering the HTTPS webhook URL in the Razorpay dashboard");
        }
        String expected = hmacSha256Hex(rawBody, webhookSecret);
        if (signatureHeader == null || !expected.equalsIgnoreCase(signatureHeader.trim())) {
            log.warn("Razorpay webhook rejected: signature mismatch");
            throw new PaymentException("Invalid webhook signature");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (Exception e) {
            throw new PaymentException("Malformed webhook JSON");
        }

        String event = root.path("event").asText("");
        JsonNode payment = root.path("payload").path("payment").path("entity");
        String orderId = payment.path("order_id").asText("");
        String paymentId = payment.path("id").asText("");

        PaymentTransaction pt = null;
        if (!orderId.isBlank()) {
            pt = paymentTransactionRepository.findByQrPayload(orderId).orElse(null);
        }
        if (pt == null && !paymentId.isBlank()) {
            pt = paymentTransactionRepository.findByNpciTxnId(paymentId).orElse(null);
        }
        if (pt == null) {
            log.warn("Razorpay webhook {}: no transaction matches order {} / payment {}", event, orderId, paymentId);
            return Map.of("status", "ignored", "reason", "no matching transaction");
        }

        boolean captured = "payment.captured".equals(event) || "order.paid".equals(event);
        boolean failed = "payment.failed".equals(event);

        if (captured && pt.getStatus() != PaymentStatus.SUCCESS) {
            pt.setStatus(PaymentStatus.SUCCESS);
            pt.setNpciTxnId(paymentId);
            pt.setSettledAt(LocalDateTime.now());
            pt.setWebhookPayload(rawBody);
            paymentTransactionRepository.save(pt);

            Booking booking = pt.getBooking();
            if (booking != null) {
                booking.setStatus(BookingStatus.CONFIRMED);
                bookingRepository.save(booking);
            }
        } else if (failed) {
            pt.setStatus(PaymentStatus.FAILED);
            pt.setWebhookPayload(rawBody);
            paymentTransactionRepository.save(pt);
        }

        return Map.of("status", "ok", "event", event, "transactionRef", pt.getTransactionRef());
    }

    private String hmacSha256Hex(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return hex.toString();
        } catch (Exception e) {
            throw new PaymentException("HMAC computation failed: " + e.getMessage());
        }
    }

    public PaymentReceiptResponse getReceipt(String transactionRef) {
        PaymentTransaction pt = paymentTransactionRepository.findByTransactionRef(transactionRef)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));
                
        Booking b = pt.getBooking();
        
        return new PaymentReceiptResponse(
                pt.getTransactionRef(),
                b != null ? b.getBookingReference() : "",
                (b != null && b.getUser() != null) ? b.getUser().getFullName() : "Rider",
                (b != null && b.getUser() != null) ? b.getUser().getEmail() : "",
                (b != null && b.getVehicle() != null) ? b.getVehicle().getModel() : "Vehicle",
                (b != null && b.getVehicle() != null && b.getVehicle().getBrand() != null) ? b.getVehicle().getBrand().getName() : "Rente@Ridee",
                pt.getAmount(),
                b != null ? b.getGstAmount() : java.math.BigDecimal.ZERO,
                pt.getPaymentMethod().name(),
                pt.getNpciTxnId(),
                pt.getStatus().name(),
                pt.getSettledAt(),
                "Thank you for booking with RenteRidee"
        );
    }
}
