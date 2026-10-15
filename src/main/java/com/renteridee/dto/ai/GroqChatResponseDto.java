package com.renteridee.dto.ai;

public record GroqChatResponseDto(
        String reply,
        String model,
        String provider,
        boolean configuredOnServer,
        String timestamp
) {}
