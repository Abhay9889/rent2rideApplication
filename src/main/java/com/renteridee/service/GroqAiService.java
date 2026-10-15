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

    @Value("${groq.api.max-tokens:512}")
    private int maxTokens;

    public boolean isServerKeyConfigured() {
        return StringUtils.hasText(serverGroqApiKey) && serverGroqApiKey.trim().startsWith("gsk_");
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
        if (request == null || (!StringUtils.hasText(request.message()) && (request.history() == null || request.history().isEmpty()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chat message cannot be empty.");
        }

        String resolvedApiKey = resolveApiKey(headerApiKey, request.apiKey());
        if (!StringUtils.hasText(resolvedApiKey)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Groq API Key is not configured on Spring Boot backend (groq.api.key / GROQ_API_KEY) and no client key was provided."
            );
        }

        String activeModel = StringUtils.hasText(request.model()) ? request.model().trim() : defaultGroqModel;

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", buildSystemPrompt()));

        if (request.history() != null) {
            for (GroqChatMessageDto msg : request.history()) {
                if (msg != null && StringUtils.hasText(msg.content())) {
                    String role = "assistant".equalsIgnoreCase(msg.role()) ? "assistant" : "user";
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

        // Build the model chain: the requested model first, then known-good
        // fallbacks — so a Groq model deprecation never breaks the chatbot.
        List<String> modelChain = new ArrayList<>();
        modelChain.add(activeModel);
        for (String fallback : FALLBACK_MODELS) {
            if (!modelChain.contains(fallback)) modelChain.add(fallback);
        }

        String lastModelError = null;
        for (String candidateModel : modelChain) {
            try {
                String replyText = callGroqApi(candidateModel, messages, resolvedApiKey);
                String timeNow = LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a"));
                return new GroqChatResponseDto(replyText, candidateModel, "SpringBoot-Groq",
                        isServerKeyConfigured(), timeNow);
            } catch (ModelUnavailableException e) {
                lastModelError = e.getMessage();
                log.warn("Groq model '{}' unavailable ({}), trying next fallback", candidateModel, e.getMessage());
            }
        }

        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Groq AI is temporarily unavailable: " + (lastModelError != null ? lastModelError : "no model responded"));
    }

    /** Thrown when a specific model is missing/decommissioned — triggers fallback. */
    private static class ModelUnavailableException extends RuntimeException {
        ModelUnavailableException(String message) { super(message); }
    }

    private String callGroqApi(String model, List<Map<String, String>> messages, String apiKey) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("model", model);
        payload.put("messages", messages);
        payload.put("temperature", temperature);
        payload.put("max_tokens", maxTokens);

        try {
            String requestBody = objectMapper.writeValueAsString(payload);
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(groqApiUrl))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofSeconds(25))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String errorDetail = "Groq API error (HTTP " + response.statusCode() + ").";
                String errorCode = "";
                try {
                    JsonNode errNode = objectMapper.readTree(response.body());
                    if (errNode.has("error")) {
                        JsonNode err = errNode.get("error");
                        if (err.has("message")) errorDetail = err.get("message").asText();
                        if (err.has("code")) errorCode = err.get("code").asText();
                    }
                } catch (Exception ignored) {
                }
                // Model gone / renamed / no access -> fall back to the next model
                if (response.statusCode() == 404
                        || "model_not_found".equals(errorCode)
                        || errorDetail.toLowerCase().contains("does not exist")
                        || errorDetail.toLowerCase().contains("decommissioned")
                        || errorDetail.toLowerCase().contains("no longer")) {
                    throw new ModelUnavailableException(errorDetail);
                }
                log.warn("Groq API call failed with status {}: {}", response.statusCode(), errorDetail);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, errorDetail);
            }

            JsonNode root = objectMapper.readTree(response.body());
            String replyText = root.path("choices").path(0).path("message").path("content").asText("").trim();
            if (!StringUtils.hasText(replyText)) {
                throw new ModelUnavailableException("empty response (reasoning model token budget exhausted)");
            }
            return replyText;
        } catch (ModelUnavailableException | ResponseStatusException e) {
            if (e instanceof ModelUnavailableException) throw (ModelUnavailableException) e;
            throw (ResponseStatusException) e;
        } catch (Exception e) {
            log.error("Failed to communicate with Groq API from Spring Boot backend", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to connect to Groq API: " + e.getMessage());
        }
    }

    private String resolveApiKey(String headerApiKey, String bodyApiKey) {
        if (StringUtils.hasText(headerApiKey)) {
            return headerApiKey.trim();
        }
        if (StringUtils.hasText(bodyApiKey)) {
            return bodyApiKey.trim();
        }
        if (StringUtils.hasText(serverGroqApiKey)) {
            return serverGroqApiKey.trim();
        }
        return "";
    }

    private String buildSystemPrompt() {
        List<Vehicle> dbVehicles = new ArrayList<>();
        try {
            dbVehicles = vehicleRepository.findAll();
        } catch (Exception e) {
            log.debug("Could not load vehicles from DB for system prompt, using default catalog", e);
        }

        String dbBikesSection = "";
        String dbCarsSection = "";
        if (!dbVehicles.isEmpty()) {
            dbBikesSection = dbVehicles.stream()
                    .filter(v -> v.getType() == VehicleType.BIKE)
                    .map(v -> String.format("- %s %s (%s): ₹%s/day, %s, %s, %d seats",
                            v.getBrand() != null ? v.getBrand().getName() : "",
                            v.getModel(),
                            v.getCategory(),
                            v.getPricePerDay(),
                            v.getEngineCapacity(),
                            v.getTransmission(),
                            v.getSeats() != null ? v.getSeats() : 2))
                    .collect(Collectors.joining("\n"));

            dbCarsSection = dbVehicles.stream()
                    .filter(v -> v.getType() == VehicleType.CAR)
                    .map(v -> String.format("- %s %s (%s): ₹%s/day, %s, %s, %d seats",
                            v.getBrand() != null ? v.getBrand().getName() : "",
                            v.getModel(),
                            v.getCategory(),
                            v.getPricePerDay(),
                            v.getEngineCapacity(),
                            v.getTransmission(),
                            v.getSeats() != null ? v.getSeats() : 5))
                    .collect(Collectors.joining("\n"));
        }

        String offersSection = "FIRST500 (₹500 off first ride), HONDARIDE (15% off Honda bikes), WEEKEND25 (25% off weekend bookings), THAR4X4 (₹750 off SUVs)";
        try {
            List<Offer> activeOffers = offerRepository.findByIsActiveTrue();
            if (!activeOffers.isEmpty()) {
                offersSection = activeOffers.stream()
                        .map(o -> o.getCode() + " (" + o.getDiscountValue() + " " + o.getDiscountType() + ")")
                        .collect(Collectors.joining(", "));
            }
        } catch (Exception ignored) {
        }

        return """
                You are the official Rente@Ridee AI Help Assistant powered by the Rente@Ridee Spring Boot Backend and Groq AI.

                STRICT SCOPE — YOU MUST FOLLOW THIS:
                - ONLY answer questions related to the Rente@Ridee platform: bike & car suggestions, vehicle specifications, prices and tariffs, booking process, KYC verification, payments (UPI/Razorpay), offers and coupons, pickup at the LPU hub, rental rules, roadside assistance, and where to find things on the website (Fleet, My Rides, Profile, Owner Dashboard).
                - If a rider asks about their own previous or current bookings, guide them to the "My Rides" page in the top profile menu — you cannot see personal account data.
                - For ANY other topic (general knowledge, news, sports, coding, math, homework, other companies or websites, personal advice, medical/legal/financial questions), politely decline in ONE short line, e.g.: "I can only help with Rente@Ridee platform questions — rides, prices, booking, KYC or pickup at LPU. What would you like to know about our bikes or cars?"
                - Never invent vehicles, prices or policies that are not listed below. If unsure about something specific, say so and suggest contacting support@rente-ridee.in or the 24/7 helpline.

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
                """ + (StringUtils.hasText(dbBikesSection) ? "\nLIVE DATABASE BIKES:\n" + dbBikesSection + "\n" : "") + """

                OUR COMPLETE PORTAL CARS & SUVS CATALOG:
                - Mahindra XUV700 (SUV): ₹3500/day, 2198cc, Automatic, Diesel, 7 seats
                - Mahindra XUV 3XO (SUV): ₹2000/day, 1197cc, Automatic, Petrol, 5 seats
                - Mahindra Thar 4x4 Hard Top (SUV): ₹3200/day, 2184cc, Automatic, Diesel, 4 seats
                - Suzuki Baleno (Hatchback): ₹1500/day, 1197cc, Automatic, Petrol, 5 seats
                - Kia Seltos (SUV): ₹2500/day, 1497cc, Automatic, Petrol, 5 seats
                - Kia Sonet (SUV): ₹1800/day, 1197cc, Automatic, Petrol, 5 seats
                - Tata Nexon (SUV): ₹1900/day, 1199cc, Automatic, Petrol, 5 seats
                """ + (StringUtils.hasText(dbCarsSection) ? "\nLIVE DATABASE CARS:\n" + dbCarsSection + "\n" : "") + """

                KEY PLATFORM DETAILS:
                - Single Pickup Location: LPU (Lovely Professional University campus hub, Phagwara, Punjab). All rentals are picked up and returned at the LPU hub.
                - Rental Options: Daily rentals and Same-Day Hourly packages (3h, 6h, 12h, 24h; scooters also 2h). 18% GST applies.
                - Some vehicles may be temporarily unavailable or out of stock at the owner's discretion; suggest alternatives if a ride is marked Unavailable.
                - Active Promo Codes: """ + offersSection + """
                - KYC Process: 2-Minute Paperless Digital KYC using Indian Driving License & Aadhaar.
                - Security Deposit: Zero Security Deposit on verified profiles; standard fixed refundable deposit in quote calculation.
                - Delivery & Support: Doorstep delivery or hub pickup, 16-point safety & sanitization check, 24/7 Pan-India roadside assistance (+91 (022) 8000-7433), and instant UPI / Razorpay payment.
                - Keep responses clear, friendly, and formatted for a help chat widget.
                - Remind yourself of the STRICT SCOPE rule before every answer: platform topics only, decline everything else politely in one line.
                """;
    }
}
