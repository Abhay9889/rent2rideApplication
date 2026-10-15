package com.renteridee.controller;

import com.renteridee.dto.feedback.FeedbackRequest;
import com.renteridee.dto.feedback.FeedbackResponse;
import com.renteridee.security.UserPrincipal;
import com.renteridee.service.FeedbackService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/feedback")
@Tag(name = "Feedback & Reviews")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @PostMapping({"", "/"})
    public ResponseEntity<FeedbackResponse> submitFeedback(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody FeedbackRequest req) {
        UUID userId = principal != null ? principal.getUser().getId() : null;
        return ResponseEntity.ok(feedbackService.submitFeedback(userId, req));
    }

    @GetMapping("/vehicle/{vehicleIdOrModel}")
    public ResponseEntity<List<FeedbackResponse>> getFeedbackForVehicle(
            @PathVariable String vehicleIdOrModel) {
        return ResponseEntity.ok(feedbackService.getFeedbackForVehicle(vehicleIdOrModel));
    }

    @GetMapping({"/recent", ""})
    public ResponseEntity<List<FeedbackResponse>> getRecentFeedbacks() {
        return ResponseEntity.ok(feedbackService.getRecentFeedbacks());
    }
}
