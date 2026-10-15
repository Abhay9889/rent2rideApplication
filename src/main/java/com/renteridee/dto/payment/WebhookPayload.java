package com.renteridee.dto.payment;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Map;

@Data
public class WebhookPayload {
    private String transactionRef;
    private String status;
    private String npciTxnId;
    private String upiVpa;
    private BigDecimal amount;
    private String signature;
    private Map<String, Object> rawPayload;
}
