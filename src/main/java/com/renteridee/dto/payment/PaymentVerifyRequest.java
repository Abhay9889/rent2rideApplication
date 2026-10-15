package com.renteridee.dto.payment;

import jakarta.validation.constraints.NotBlank;

public record PaymentVerifyRequest(
    @NotBlank String transactionRef,
    String npciTxnId
) {}
