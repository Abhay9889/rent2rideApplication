package com.renteridee.dto.ai;

import java.util.List;

public record GroqChatRequestDto(
        String message,
        List<GroqChatMessageDto> history,
        String apiKey,
        String model
) {}
