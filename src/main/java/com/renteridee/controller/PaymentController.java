package com.renteridee.controller;

import com.renteridee.dto.payment.*;
import com.renteridee.service.PaymentService;
import com.renteridee.security.UserPrincipal;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
@Tag(name="Payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /** Public: checkout UI reads sandbox-mode flag + UPI payee (no secrets). */
    @GetMapping("/config")
    public ResponseEntity<java.util.Map<String, Object>> getPaymentsConfig() {
        return ResponseEntity.ok(paymentService.getPaymentsConfig());
    }

    @GetMapping("/my-payments")
    public ResponseEntity<List<PaymentHistoryResponse>> getMyPayments(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(paymentService.getPaymentHistory(principal.getUser().getId()));
    }

    @PostMapping("/upi/generate-qr")
    public ResponseEntity<UpiQrResponse> generateUpiQr(@Valid @RequestBody UpiQrRequest req) {
        return ResponseEntity.ok(paymentService.generateUpiQr(req));
    }

    @PostMapping("/razorpay/create-order")
    public ResponseEntity<RazorpayOrderResponse> createRazorpayOrder(@Valid @RequestBody RazorpayOrderRequest req) {
        return ResponseEntity.ok(paymentService.createRazorpayOrder(req));
    }

    @PostMapping("/razorpay/verify")
    public ResponseEntity<PaymentVerifyResponse> verifyRazorpayPayment(@Valid @RequestBody RazorpayVerifyRequest req) {
        return ResponseEntity.ok(paymentService.verifyRazorpayPayment(req));
    }

    @GetMapping("/status/{transactionRef}")
    public ResponseEntity<PaymentStatusResponse> getTransactionStatus(@PathVariable String transactionRef) {
        return ResponseEntity.ok(paymentService.getTransactionStatus(transactionRef));
    }

    @PostMapping("/simulate-success/{transactionRef}")
    public ResponseEntity<PaymentVerifyResponse> simulateSuccess(@PathVariable String transactionRef) {
        return ResponseEntity.ok(paymentService.simulateSuccess(transactionRef));
    }

    @PostMapping("/upi/verify")
    public ResponseEntity<PaymentVerifyResponse> verifyPayment(@Valid @RequestBody PaymentVerifyRequest req) {
        return ResponseEntity.ok(paymentService.verifyPayment(req));
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> handleWebhook(
            @RequestBody WebhookPayload payload,
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature) {
        paymentService.handleWebhook(payload, signature);
        return ResponseEntity.ok().build();
    }

    /**
     * Official Razorpay webhook endpoint (configure in the Razorpay dashboard:
     * https://<host>/api/v1/payments/webhook/razorpay, event: payment.captured,
     * payment.failed, order.paid). Signature-verified with razorpay.webhook.secret.
     */
    @PostMapping("/webhook/razorpay")
    public ResponseEntity<java.util.Map<String, String>> handleRazorpayWebhook(
            @RequestBody(required = false) String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        return ResponseEntity.ok(paymentService.handleRazorpayWebhook(rawBody, signature));
    }

    @GetMapping("/receipt/{transactionRef}")
    public ResponseEntity<PaymentReceiptResponse> getReceipt(@PathVariable String transactionRef) {
        return ResponseEntity.ok(paymentService.getReceipt(transactionRef));
    }
}
