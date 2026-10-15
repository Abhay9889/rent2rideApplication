package com.renteridee.dto.payment;

import java.math.BigDecimal;
import java.util.Map;

public record UpiQrResponse(
    String transactionRef,
    String qrPayload,
    String qrImageBase64,
    BigDecimal amount,
    String status,
    Map<String, String> intentLinks
) {}
