package com.renteridee.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {

    @InjectMocks
    private GlobalExceptionHandler globalExceptionHandler;

    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        request = new MockHttpServletRequest();
        ((MockHttpServletRequest) request).setRequestURI("/api/test");
    }

    @Test
    @DisplayName("Handle ResourceNotFoundException - Returns 404 ProblemDetail")
    void handleResourceNotFoundException_Returns404ProblemDetail() {
        ResourceNotFoundException ex = new ResourceNotFoundException("User not found");

        ProblemDetail result = globalExceptionHandler.handleResourceNotFoundException(ex, request);

        assertEquals(HttpStatus.NOT_FOUND.value(), result.getStatus());
        assertEquals("Resource Not Found", result.getTitle());
        assertEquals("User not found", result.getDetail());
        assertEquals(URI.create("urn:problem-type:RESOURCE_NOT_FOUND"), result.getType());
        assertEquals(URI.create("/api/test"), result.getInstance());
    }

    @Test
    @DisplayName("Handle ImmutableFieldException - Returns 403 ProblemDetail")
    void handleImmutableFieldException_Returns403ProblemDetail() {
        ImmutableFieldException ex = new ImmutableFieldException("Cannot update email");

        ProblemDetail result = globalExceptionHandler.handleImmutableFieldException(ex, request);

        assertEquals(HttpStatus.FORBIDDEN.value(), result.getStatus());
        assertEquals("Immutable Field Update Attempted", result.getTitle());
        assertEquals("Cannot update email", result.getDetail());
        assertEquals(URI.create("urn:problem-type:IMMUTABLE_FIELD"), result.getType());
    }

    @Test
    @DisplayName("Handle FileValidationException - Returns 400 ProblemDetail")
    void handleFileValidationException_Returns400ProblemDetail() {
        FileValidationException ex = new FileValidationException("Invalid file type");

        ProblemDetail result = globalExceptionHandler.handleFileValidationException(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST.value(), result.getStatus());
        assertEquals("Invalid File", result.getTitle());
        assertEquals("Invalid file type", result.getDetail());
        assertEquals(URI.create("urn:problem-type:FILE_VALIDATION_ERROR"), result.getType());
    }

    @Test
    @DisplayName("Handle RateLimitExceededException - Returns 429 ProblemDetail")
    void handleRateLimitExceededException_Returns429ProblemDetail() {
        RateLimitExceededException ex = new RateLimitExceededException("Too many requests");

        ProblemDetail result = globalExceptionHandler.handleRateLimitExceededException(ex, request);

        assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), result.getStatus());
        assertEquals("Rate Limit Exceeded", result.getTitle());
        assertEquals("Too many requests", result.getDetail());
        assertEquals(URI.create("urn:problem-type:RATE_LIMIT_EXCEEDED"), result.getType());
    }

    @Test
    @DisplayName("Handle DuplicateResourceException - Returns 409 ProblemDetail")
    void handleDuplicateResourceException_Returns409ProblemDetail() {
        DuplicateResourceException ex = new DuplicateResourceException("User already exists");

        ProblemDetail result = globalExceptionHandler.handleDuplicateResourceException(ex, request);

        assertEquals(HttpStatus.CONFLICT.value(), result.getStatus());
        assertEquals("Duplicate Resource", result.getTitle());
        assertEquals("User already exists", result.getDetail());
        assertEquals(URI.create("urn:problem-type:DUPLICATE_RESOURCE"), result.getType());
    }

    @Test
    @DisplayName("Handle InvalidOtpException - Returns 401 ProblemDetail")
    void handleInvalidOtpException_Returns401ProblemDetail() {
        InvalidOtpException ex = new InvalidOtpException("OTP is incorrect");

        ProblemDetail result = globalExceptionHandler.handleInvalidOtpException(ex, request);

        assertEquals(HttpStatus.UNAUTHORIZED.value(), result.getStatus());
        assertEquals("Invalid OTP", result.getTitle());
        assertEquals("OTP is incorrect", result.getDetail());
        assertEquals(URI.create("urn:problem-type:INVALID_OTP"), result.getType());
    }

    @Test
    @DisplayName("Handle PaymentException - Returns 402 ProblemDetail")
    void handlePaymentException_Returns402ProblemDetail() {
        PaymentException ex = new PaymentException("Payment failed");

        ProblemDetail result = globalExceptionHandler.handlePaymentException(ex, request);

        assertEquals(HttpStatus.PAYMENT_REQUIRED.value(), result.getStatus());
        assertEquals("Payment Required", result.getTitle());
        assertEquals("Payment failed", result.getDetail());
        assertEquals(URI.create("urn:problem-type:PAYMENT_FAILED"), result.getType());
    }

    @Test
    @DisplayName("Handle MethodArgumentNotValidException - Returns 400 With Field Errors")
    void handleMethodArgumentNotValidException_Returns400WithFieldErrors() {
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        BindingResult bindingResult = mock(BindingResult.class);
        
        FieldError fieldError = new FieldError("user", "email", "must be a well-formed email address");
        when(ex.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getAllErrors()).thenReturn(List.of(fieldError));

        ProblemDetail result = globalExceptionHandler.handleValidationExceptions(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST.value(), result.getStatus());
        assertEquals("Validation Failed", result.getTitle());
        assertEquals("One or more fields failed validation", result.getDetail());
        assertEquals(URI.create("urn:problem-type:VALIDATION_ERROR"), result.getType());
        
        assertNotNull(result.getProperties());
        assertTrue(result.getProperties().containsKey("errors"));
        
        @SuppressWarnings("unchecked")
        Map<String, String> errors = (Map<String, String>) result.getProperties().get("errors");
        assertEquals(1, errors.size());
        assertEquals("must be a well-formed email address", errors.get("email"));
    }

    @Test
    @DisplayName("Handle Generic Exception - Returns 500 ProblemDetail")
    void handleGenericException_Returns500ProblemDetail() {
        Exception ex = new Exception("Unexpected error occurred");

        ProblemDetail result = globalExceptionHandler.handleGenericException(ex, request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.value(), result.getStatus());
        assertEquals("Internal Server Error", result.getTitle());
        assertEquals("An unexpected error occurred", result.getDetail());
        assertEquals(URI.create("urn:problem-type:INTERNAL_ERROR"), result.getType());
    }
}
