package com.renteridee.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.renteridee.dto.ai.GroqChatMessageDto;
import com.renteridee.dto.ai.GroqChatRequestDto;
import com.renteridee.dto.ai.GroqChatResponseDto;
import com.renteridee.entity.Offer;
import com.renteridee.entity.Vehicle;
import com.renteridee.enums.VehicleType;
import com.renteridee.repository.OfferRepository;
import com.renteridee.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GroqAiService {

    private final VehicleRepository vehicleRepository;
    private final OfferRepository offerRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    @Value("${groq.api.key:}")
    private String serverGroqApiKey;

    @Value("${groq.api.url:https://api.groq.com/openai/v1/chat/completions}")
    private String groqApiUrl;

    @Value("${groq.api.model:openai/gpt-oss-120b}")
    private String defaultGroqModel;

    /** Tried in order when the configured model is unavailable/decommissioned. */
    private static final List<String> FALLBACK_MODELS = List.of(
            "openai/gpt-oss-120b",
            "openai/gpt-oss-20b",
            "qwen/qwen3.8-27b"
    );

    @Value("${groq.api.temperature:0.5}")
    private double temperature;

    @Value("${groq.api.max-tokens:1024}")
    private int maxTokens;

    public boolean isServerKeyConfigured() {
        return StringUtils.hasText(serverGroqApiKey)
                && serverGroqApiKey.trim().startsWith("gsk_");
    }

    public Map<String, Object> getStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("configuredOnServer", isServerKeyConfigured());
        status.put("model", defaultGroqModel);
        status.put("provider", "Spring Boot Groq AI Backend");
        status.put("endpoint", "/api/v1/ai/chat");
        return status;
    }

    @Transactional(readOnly = true)
    public GroqChatResponseDto chat(GroqChatRequestDto request, String headerApiKey) {
        if (request == null || (!StringUtils.hasText(request.message())
                && (request.history() == null || request.history().isEmpty()))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Chat message cannot be empty."
            );
        }

        String resolvedApiKey = resolveApiKey(headerApiKey, request.apiKey());
        if (!StringUtils.hasText(resolvedApiKey)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Groq API key is not configured on the backend. Check GROQ_API_KEY in the backend environment."
            );
        }

        String activeModel = StringUtils.hasText(request.model())
                ? request.model().trim()
                : defaultGroqModel;

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", buildSystemPrompt()));

        if (request.history() != null) {
            for (GroqChatMessageDto msg : request.history()) {
                if (msg != null && StringUtils.hasText(msg.content())) {
                    String role = "assistant".equalsIgnoreCase(msg.role())
                            ? "assistant"
                            : "user";
                    messages.add(Map.of("role", role, "content", msg.content().trim()));
                }
            }
        }

        if (StringUtils.hasText(request.message())) {
            String trimmedMsg = request.message().trim();
            boolean alreadyLastInHistory = !messages.isEmpty()
                    && "user".equals(messages.get(messages.size() - 1).get("role"))
                    && trimmedMsg.equals(messages.get(messages.size() - 1).get("content"));
            if (!alreadyLastInHistory) {
                messages.add(Map.of("role", "user", "content", trimmedMsg));
            }
        }

        // Try the requested model first, then known fallback models.
        List<String> modelChain = new ArrayList<>();
        modelChain.add(activeModel);
        for (String fallback : FALLBACK_MODELS) {
            if (!modelChain.contains(fallback)) {
                modelChain.add(fallback);
            }
        }

        String lastModelError = null;
        for (String candidateModel : modelChain) {
            try {
                String replyText = callGroqApi(candidateModel, messages, resolvedApiKey);
                String timeNow = LocalTime.now()
                        .format(DateTimeFormatter.ofPattern("hh:mm a"));
                return new GroqChatResponseDto(
                        replyText,
                        candidateModel,
                        "SpringBoot-Groq",
                        isServerKeyConfigured(),
                        timeNow
                );
            } catch (ModelUnavailableException e) {
                lastModelError = e.getMessage();
                log.warn(
                        "Groq model '{}' unavailable ({}); trying the next fallback",
                        candidateModel,
                        e.getMessage()
                );
            }
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Groq AI is temporarily unavailable: "
                        + (lastModelError != null ? lastModelError : "no model responded")
        );
    }

    /** Thrown when a specific model is unavailable; the next model can be tried. */
    private static class ModelUnavailableException extends RuntimeException {
        ModelUnavailableException(String message) {
            super(message);
        }
    }

    private String callGroqApi(
            String model,
            List<Map<String, String>> messages,
            String apiKey
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("model", model);
        payload.put("messages", messages);
        payload.put("temperature", temperature);
        // Groq recommends max_completion_tokens; max_tokens is deprecated.
        payload.put("max_completion_tokens", Math.max(maxTokens, 1024));

        // A low reasoning effort helps the reasoning model return a concise chat answer
        // without consuming the entire completion-token budget on internal reasoning.
        if (model.startsWith("openai/gpt-oss-") || model.startsWith("qwen/qwen3.8-")) {
            payload.put("reasoning_effort", "low");
        }

        try {
            String requestBody = objectMapper.writeValueAsString(payload);
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(groqApiUrl))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofSeconds(35))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    httpRequest,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String errorDetail = "Groq API returned HTTP " + response.statusCode() + ".";
                String errorCode = "";

                try {
                    JsonNode errorRoot = objectMapper.readTree(response.body());
                    JsonNode errorNode = errorRoot.path("error");
                    if (errorNode.hasNonNull("message")) {
                        errorDetail = errorNode.path("message").asText(errorDetail);
                    }
                    if (errorNode.hasNonNull("code")) {
                        errorCode = errorNode.path("code").asText("");
                    }
                } catch (Exception ignored) {
                    // Keep the safe status-based error if the body is not JSON.
                }

                String normalizedError = errorDetail.toLowerCase();
                if (response.statusCode() == 404
                        || "model_not_found".equalsIgnoreCase(errorCode)
                        || normalizedError.contains("does not exist")
                        || normalizedError.contains("decommissioned")
                        || normalizedError.contains("model not found")
                        || normalizedError.contains("no longer available")) {
                    throw new ModelUnavailableException(errorDetail);
                }

                // Log status and provider message only; never log the API key or request headers.
                log.warn(
                        "Groq API returned HTTP {} for model '{}': {}",
                        response.statusCode(),
                        model,
                        errorDetail
                );
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Groq API request failed with HTTP " + response.statusCode() + "."
                );
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode choice = root.path("choices").path(0);
            String replyText = choice.path("message").path("content").asText("").trim();

            if (!StringUtils.hasText(replyText)) {
                throw new ModelUnavailableException(
                        "The model returned an empty message; trying another model."
                );
            }

            return replyText;

        } catch (ModelUnavailableException e) {
            throw e;
        } catch (ResponseStatusException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while waiting for Groq API response");
            throw new ResponseStatusException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "Groq API request was interrupted."
            );
        } catch (Exception e) {
            log.error(
                    "Failed to communicate with Groq API from the Spring Boot backend: {}",
                    e.getClass().getSimpleName()
            );
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Failed to connect to the Groq API."
            );
        }
    }

    /** Prefer the private Render key over any client-supplied key. */
    private String resolveApiKey(String headerApiKey, String bodyApiKey) {
        if (StringUtils.hasText(serverGroqApiKey)) {
            return serverGroqApiKey.trim();
        }
        if (StringUtils.hasText(headerApiKey)) {
            return headerApiKey.trim();
        }
        if (StringUtils.hasText(bodyApiKey)) {
            return bodyApiKey.trim();
        }
        return "";
    }

    private String buildSystemPrompt() {
        List<Vehicle> dbVehicles = new ArrayList<>();
        try {
            dbVehicles = vehicleRepository.findAll();
        } catch (Exception e) {
            log.debug(
                    "Could not load vehicles from DB for the system prompt; using default catalog",
                    e
            );
        }

        String dbBikesSection = "";
        String dbCarsSection = "";

        if (!dbVehicles.isEmpty()) {
            dbBikesSection = dbVehicles.stream()
                    .filter(v -> v.getType() == VehicleType.BIKE)
                    .map(v -> String.format(
                            "- %s %s (%s): ₹%s/day, %s, %s, %d seats",
                            v.getBrand() != null ? v.getBrand().getName() : "",
                            v.getModel(),
                            v.getCategory(),
                            v.getPricePerDay(),
                            v.getEngineCapacity(),
                            v.getTransmission(),
                            v.getSeats() != null ? v.getSeats() : 2
                    ))
                    .collect(Collectors.joining("\n"));

            dbCarsSection = dbVehicles.stream()
                    .filter(v -> v.getType() == VehicleType.CAR)
                    .map(v -> String.format(
                            "- %s %s (%s): ₹%s/day, %s, %s, %d seats",
                            v.getBrand() != null ? v.getBrand().getName() : "",
                            v.getModel(),
                            v.getCategory(),
                            v.getPricePerDay(),
                            v.getEngineCapacity(),
                            v.getTransmission(),
                            v.getSeats() != null ? v.getSeats() : 5
                    ))
                    .collect(Collectors.joining("\n"));
        }

        String offersSection = "FIRST500 (₹500 off first ride), HONDARIDE (15% off Honda bikes), "
                + "WEEKEND25 (25% off weekend bookings), THAR4X4 (₹750 off SUVs)";
        try {
            List<Offer> activeOffers = offerRepository.findByIsActiveTrue();
            if (!activeOffers.isEmpty()) {
                offersSection = activeOffers.stream()
                        .map(o -> o.getCode() + " (" + o.getDiscountValue()
                                + " " + o.getDiscountType() + ")")
                        .collect(Collectors.joining(", "));
            }
        } catch (Exception e) {
            log.debug("Could not load active offers for the Groq system prompt", e);
        }

        return """
                You are Rudra, the official Rent2Ride AI Help Assistant powered by the Rent2Ride Spring Boot Backend and Groq AI.
                Always introduce yourself as Rudra if the rider asks who you are.

                STRICT SCOPE — YOU MUST FOLLOW THIS:
                - ONLY answer questions related to the Rent2Ride platform: bike and car suggestions, vehicle specifications, prices and tariffs, booking process, KYC verification, payments (UPI/Razorpay), offers and coupons, pickup at the LPU hub, rental rules, roadside assistance, and where to find things on the website (Fleet, My Rides, Profile, Owner Dashboard).
                - If a rider asks about their own previous or current bookings, guide them to the "My Rides" page in the top profile menu — you cannot see personal account data.
                - For ANY other topic (general knowledge, news, sports, coding, math, homework, other companies or websites, personal advice, medical/legal/financial questions), politely decline in ONE short line, e.g.: "I can only help with Rent2Ride platform questions — rides, prices, booking, KYC or pickup at LPU. What would you like to know about our bikes or cars?"
                - Never invent vehicles, prices or policies that are not listed below. If unsure about something specific, say so and suggest contacting support@rente-ridee.in or the Rent2Ride support helplines.

                Help users politely, concisely, and accurately with questions about our bikes, cars, pricing, booking process, KYC, and policies.

                OUR COMPLETE PORTAL BIKES CATALOG:
                - Royal Enfield Classic 350 (Cruiser): ₹1200/day, 349cc, Manual, 35 kmpl, 2 seats
                - Royal Enfield Hunter 350 (Scrambler): ₹1000/day, 349cc, Manual, 36 kmpl, 2 seats
                - Royal Enfield Meteor 350 (Cruiser): ₹1300/day, 349cc, Manual, 35 kmpl, 2 seats
                - Royal Enfield Bullet 350 (Cruiser): ₹1100/day, 349cc, Manual, 37 kmpl, 2 seats
                - Royal Enfield Himalayan (Adventure): ₹1500/day, 452cc, Manual, 30 kmpl, 2 seats
                - TVS Apache RTR 160 (Sport): ₹600/day, 159.7cc, Manual, 45 kmpl, 2 seats
                - Jawa 42 (Cruiser): ₹1100/day, 294.72cc, Manual, 33 kmpl, 2 seats
                - Yezdi Scrambler (Scrambler): ₹1300/day, 334cc, Manual, 30 kmpl, 2 seats
                - Yezdi Adventure (Adventure): ₹1500/day, 334cc, Manual, 30 kmpl, 2 seats
                - Honda Activa 125 Premium (Scooter): ₹650/day, 124cc, Automatic, 50 kmpl, 2 seats
                """
                + (StringUtils.hasText(dbBikesSection)
                    ? "\nLIVE DATABASE BIKES:\n" + dbBikesSection + "\n"
                    : "")
                + """

                OUR COMPLETE PORTAL CARS & SUVs CATALOG:
                - Mahindra XUV700 (SUV): ₹3500/day, 2198cc, Automatic, Diesel, 7 seats
                - Mahindra XUV 3XO (SUV): ₹2000/day, 1197cc, Automatic, Petrol, 5 seats
                - Mahindra Thar 4x4 Hard Top (SUV): ₹3200/day, 2184cc, Automatic, Diesel, 4 seats
                - Suzuki Baleno (Hatchback): ₹1500/day, 1197cc, Automatic, Petrol, 5 seats
                - Kia Seltos (SUV): ₹2500/day, 1497cc, Automatic, Petrol, 5 seats
                - Kia Sonet (SUV): ₹1800/day, 1197cc, Automatic, Petrol, 5 seats
                - Tata Nexon (SUV): ₹1900/day, 1199cc, Automatic, Petrol, 5 seats
                """
                + (StringUtils.hasText(dbCarsSection)
                    ? "\nLIVE DATABASE CARS:\n" + dbCarsSection + "\n"
                    : "")
                + """

                KEY PLATFORM DETAILS:
                - Single Pickup Location: LPU (Lovely Professional University campus hub, Phagwara, Punjab). All rentals are picked up and returned at the LPU hub.
                - Rental Options: Daily rentals and Same-Day Hourly packages (3h, 6h, 12h, 24h; scooters also 2h). 18% GST applies.
                - Some vehicles may be temporarily unavailable or out of stock at the owner's discretion; suggest alternatives if a ride is marked Unavailable.
                - Active Promo Codes: """ + offersSection + """
                - KYC Process: 2-Minute Paperless Digital KYC using Indian Driving License and Aadhaar.
                - Security Deposit: Zero Security Deposit on verified profiles; standard fixed refundable deposit in quote calculation.
                - Delivery & Support: Doorstep delivery or hub pickup, 16-point safety and sanitization check, 24/7 Pan-India roadside assistance (+91 91610 87700 / +91 63920 91260), and instant UPI / Razorpay payment.
                - Keep responses clear, friendly, and formatted for a help chat widget.
                - Remind yourself of the STRICT SCOPE rule before every answer: platform topics only, decline everything else politely in one line.
                """;
    }
}
