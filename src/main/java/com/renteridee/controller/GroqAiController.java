package com.renteridee.controller;

import com.renteridee.dto.ai.GroqChatRequestDto;
import com.renteridee.dto.ai.GroqChatResponseDto;
import com.renteridee.service.GroqAiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
@Tag(name = "Groq AI Assistant", description = "Rente@Ridee Groq AI Help Assistant Endpoints")
public class GroqAiController {

    private final GroqAiService groqAiService;

    @GetMapping("/status")
    @Operation(summary = "Check Groq AI backend configuration status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(groqAiService.getStatus());
    }

    @PostMapping("/chat")
    @Operation(summary = "Send a chat prompt to Groq AI via the Spring Boot backend")
    public ResponseEntity<GroqChatResponseDto> chat(
            @RequestBody GroqChatRequestDto request,
            @RequestHeader(value = "X-Groq-Api-Key", required = false) String headerApiKey
    ) {
        return ResponseEntity.ok(groqAiService.chat(request, headerApiKey));
    }
}
