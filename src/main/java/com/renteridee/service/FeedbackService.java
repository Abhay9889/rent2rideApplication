package com.renteridee.service;

import com.renteridee.dto.feedback.FeedbackRequest;
import com.renteridee.dto.feedback.FeedbackResponse;
import com.renteridee.entity.Feedback;
import com.renteridee.entity.User;
import com.renteridee.repository.FeedbackRepository;
import com.renteridee.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final UserRepository userRepository;

    public FeedbackResponse submitFeedback(UUID userId, FeedbackRequest req) {
        Feedback fb = new Feedback();
        fb.setVehicleId(req.vehicleId() != null ? req.vehicleId() : "general");
        fb.setVehicleModel(req.vehicleModel() != null ? req.vehicleModel() : "Vehicle");

        String userName = req.userName();
        if (userId != null) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                fb.setUser(user);
                if (userName == null || userName.isBlank()) {
                    userName = user.getFullName();
                }
            }
        }
        fb.setUserName(userName != null && !userName.isBlank() ? userName : "Verified Rider");
        fb.setRating(req.rating() != null ? req.rating() : 5.0);
        fb.setComment(req.comment() != null ? req.comment() : "Great ride experience!");
        fb.setRideHours(req.rideHours() != null ? req.rideHours() : 3);
        fb.setBookingReference(req.bookingReference());
        fb.setCreatedAt(LocalDateTime.now());

        Feedback saved = feedbackRepository.save(fb);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> getFeedbackForVehicle(String vehicleIdOrModel) {
        List<Feedback> list = feedbackRepository.findByVehicleIdOrderByCreatedAtDesc(vehicleIdOrModel);
        if (list.isEmpty()) {
            list = feedbackRepository.findByVehicleModelIgnoreCaseOrderByCreatedAtDesc(vehicleIdOrModel);
        }
        return list.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<FeedbackResponse> getRecentFeedbacks() {
        return feedbackRepository.findTop20ByOrderByCreatedAtDesc()
                .stream().map(this::toDto).collect(Collectors.toList());
    }

    private FeedbackResponse toDto(Feedback fb) {
        return new FeedbackResponse(
                fb.getId(),
                fb.getVehicleId(),
                fb.getVehicleModel(),
                fb.getUserName(),
                fb.getRating(),
                fb.getComment(),
                fb.getRideHours(),
                fb.getBookingReference(),
                fb.getCreatedAt()
        );
    }
}
