# RenteRidee Backend — Vehicle & Bike Rental Engine

Enterprise-grade Spring Boot 3.3.x backend for **RenteRidee**, providing bike and car rentals across Indian city hubs with digital KYC, real-time quotes, and an NPCI-compliant UPI payment gateway.

---

## 🛠️ Tech Stack & Architecture

- **Java**: 21 (Eclipse Temurin)
- **Framework**: Spring Boot 3.3.5 (Spring Web, Spring Security, Spring Data JPA, Actuator)
- **Database**: PostgreSQL 16 with Flyway schema migrations (`V1__init_schema.sql`, `V2__seed_data.sql`)
- **Cache & Rate Limiting**: Redis 7 via Spring Data Redis (`StringRedisTemplate`, Token Bucket rate limiting, Idempotency store)
- **Authentication**: JWT (HMAC-SHA256, 15m access token, 7d refresh token) + BCrypt (cost factor 12) + Redis-backed OTP
- **Storage**: AWS S3 / MinIO via AWS Java SDK v2 (`software.amazon.awssdk:s3:2.28.0`)
- **Documentation**: OpenAPI 3 / Swagger UI via `springdoc-openapi-starter-webmvc-ui:2.6.0`
- **Error Handling**: RFC 7807 `ProblemDetail` with uniform JSON structure

---

## 📂 Project Structure

```
renteridee-backend/
├── pom.xml
├── Dockerfile
├── docker-compose.yml
└── src/
    └── main/
        ├── java/com/renteridee/
        │   ├── RenteRideeApplication.java
        │   ├── config/
        │   │   ├── AppProperties.java
        │   │   ├── JwtProperties.java
        │   │   ├── RedisConfig.java
        │   │   ├── S3Config.java
        │   │   └── SecurityConfig.java
        │   ├── controller/
        │   │   ├── AuthController.java
        │   │   ├── BookingController.java
        │   │   ├── BrandController.java
        │   │   ├── OfferController.java
        │   │   ├── PaymentController.java
        │   │   ├── UserController.java
        │   │   └── VehicleController.java
        │   ├── dto/
        │   │   ├── auth/ (OtpSendRequest, LoginRequest, SignupRequest, AuthResponse, ...)
        │   │   ├── booking/ (QuoteRequest, QuoteResponse, CreateBookingRequest, BookingResponse)
        │   │   ├── offer/ (ValidateCouponRequest, ValidateCouponResponse, OfferResponse)
        │   │   ├── payment/ (UpiQrRequest, UpiQrResponse, PaymentVerifyRequest, WebhookPayload, ...)
        │   │   ├── user/ (UserProfileResponse, UpdateProfileRequest, AvatarResponse, KycInfo)
        │   │   └── vehicle/ (VehicleResponse, VehicleDetailResponse, BrandResponse, ColorSwatch)
        │   ├── entity/
        │   │   ├── Booking.java
        │   │   ├── Brand.java
        │   │   ├── KycVerification.java
        │   │   ├── Offer.java
        │   │   ├── PaymentTransaction.java
        │   │   ├── User.java
        │   │   ├── Vehicle.java
        │   │   └── VehicleColor.java
        │   ├── enums/
        │   │   ├── AadhaarKycStatus.java
        │   │   ├── BookingStatus.java
        │   │   ├── CategoryRestriction.java
        │   │   ├── DeliveryMode.java
        │   │   ├── DiscountType.java
        │   │   ├── LicenseStatus.java
        │   │   ├── PaymentMethod.java
        │   │   ├── PaymentStatus.java
        │   │   ├── Role.java
        │   │   ├── VehicleCategory.java
        │   │   └── VehicleType.java
        │   ├── exception/
        │   │   ├── GlobalExceptionHandler.java (RFC 7807 ProblemDetail)
        │   │   ├── DuplicateResourceException.java
        │   │   ├── FileValidationException.java
        │   │   ├── ImmutableFieldException.java
        │   │   ├── InvalidOtpException.java
        │   │   ├── PaymentException.java
        │   │   ├── RateLimitExceededException.java
        │   │   └── ResourceNotFoundException.java
        │   ├── repository/
        │   │   ├── BookingRepository.java
        │   │   ├── BrandRepository.java
        │   │   ├── KycVerificationRepository.java
        │   │   ├── OfferRepository.java
        │   │   ├── PaymentTransactionRepository.java
        │   │   ├── UserRepository.java
        │   │   ├── VehicleRepository.java
        │   │   └── VehicleSpecification.java
        │   ├── security/
        │   │   ├── JwtAuthFilter.java
        │   │   ├── JwtTokenProvider.java
        │   │   ├── RateLimiterService.java
        │   │   └── UserPrincipal.java
        │   └── service/
        │       ├── AuthService.java
        │       ├── BookingService.java
        │       ├── BrandService.java
        │       ├── OfferService.java
        │       ├── OtpService.java
        │       ├── PaymentService.java
        │       ├── S3Service.java
        │       ├── UserService.java
        │       └── VehicleService.java
        └── resources/
            ├── application.yml
            └── db/migration/
                ├── V1__init_schema.sql
                └── V2__seed_data.sql
```

---

## 🚀 Quickstart with Docker Compose

Run the entire cluster (Spring Boot App + PostgreSQL 16 + Redis 7):

```bash
docker-compose up --build
```

The Compose setup explicitly enables simulated UPI payment success for local testing. Outside this local sandbox, leave `PAYMENTS_TEST_MODE=false` (the application default) and configure a real payment provider and verified payee VPA; the simulated verification endpoints are not a substitute for live payment settlement.

- **App Server**: `http://localhost:8080`
- **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON**: `http://localhost:8080/v3/api-docs`
- **Actuator Health**: `http://localhost:8080/actuator/health`

---

## 📡 RESTful API Endpoints Summary

### 1. Authentication & Security (`/api/v1/auth`)
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/v1/auth/otp/send` | Request 6-digit OTP (Redis-backed, rate-limited to 3/10min) |
| `POST` | `/api/v1/auth/otp/verify` | Verify OTP & issue JWT access (15m) + refresh token (7d) |
| `POST` | `/api/v1/auth/login` | Email/password login returning JWT tokens |
| `POST` | `/api/v1/auth/signup` | Register rider account with optional DL number |
| `POST` | `/api/v1/auth/refresh-token` | Exchange refresh token for new access token |
| `GET` | `/api/v1/auth/oauth2/callback/google` | Google OAuth2 code exchange callback |
| `GET` | `/api/v1/auth/oauth2/callback/github` | GitHub OAuth2 code exchange callback |

### 2. User Profile & Digital KYC (`/api/v1/users`)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/users/me` | Current user profile, avatar, and digital KYC status |
| `PUT` | `/api/v1/users/me` | Update editable personal info (`fullName`, `dob`, `phone`, `cityHub`, `address`, `emergencyContact`). **Rejects changes to `licenseNumber` or `aadhaarMasked` with 403 Forbidden** |
| `POST` | `/api/v1/users/me/avatar` | Upload profile image (JPEG/PNG/WEBP, max 5MB) to S3/MinIO |
| `DELETE` | `/api/v1/users/me/avatar` | Remove current avatar |

### 3. Vehicles & Brands Catalog (`/api/v1/vehicles`, `/api/v1/brands`)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/vehicles` | Filter vehicles by `type` (bike/car), `brand`, `category`, and `search`. Includes color swatches & live pricing |
| `GET` | `/api/v1/vehicles/{id}` | Detailed specifications & brand details for VehicleViewer modal |
| `GET` | `/api/v1/brands` | List all active brands with logos, taglines, vehicle counts, and default promo coupons |
| `GET` | `/api/v1/brands/{id}` | Single brand details by slug (`honda`, `royal-enfield`, etc.) |

### 4. Bookings Engine (`/api/v1/bookings`)
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/v1/bookings/calculate-quote` | Itemized rental quote (Base tariff, ₹149 Helmet/RSA fee, Coupon discount, 18% GST) without creating a booking |
| `POST` | `/api/v1/bookings` | Create new booking in `PENDING_PAYMENT` status. Supports `Idempotency-Key` header |
| `GET` | `/api/v1/bookings/{id}` | Booking summary & status |
| `GET` | `/api/v1/bookings/my-bookings` | Current user's ride passes and history |

### 5. Primary UPI Payment Gateway (`/api/v1/payments`)
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/v1/payments/upi/generate-qr` | Generates dynamic NPCI-compliant UPI QR payload (`upi://pay?pa=...`) and deep links for Google Pay (`tez://`), PhonePe (`phonepe://`), Paytm (`paytmmp://`) |
| `POST` | `/api/v1/payments/upi/verify` | Verify payment status with NPCI UTR / Bank reference |
| `POST` | `/api/v1/payments/webhook` | Idempotent PSP webhook handler with HMAC-SHA256 signature verification. Flips booking to `CONFIRMED` upon success |
| `GET` | `/api/v1/payments/receipt/{transactionRef}` | Structured tax invoice & settlement receipt |

### 6. Offers & Promo Coupons (`/api/v1/offers`)
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/offers` | List active promotional offers (`FIRST500`, `HONDARIDE`, `WEEKEND25`, `THAR4X4`) |
| `POST` | `/api/v1/offers/validate` | Validates coupon eligibility against vehicle category, minimum rental days, expiry, and usage limits |

---

## 🔒 Security & Data Integrity Features

1. **Password Hashing**: BCrypt with strength factor 12.
2. **Rate Limiting**: Redis Token Bucket restricts `/api/v1/auth/otp/send` to **3 requests per 10 minutes** per phone number and per client IP.
3. **Immutability of Verified KYC**: KYC government identity fields (`licenseNumber`, `aadhaarMasked`) cannot be altered via `PUT /api/v1/users/me`; attempts trigger `ImmutableFieldException` returning **HTTP 403 Forbidden**.
4. **Idempotency Protection**: Booking creation and payment webhooks verify `Idempotency-Key` stored in Redis (24-hour TTL) to prevent double billing or duplicate reservations.
5. **Validation**: Jakarta Bean Validation (`@Pattern(regexp = "^[6-9]\\d{9}$")` for Indian 10-digit mobile numbers, `@Email`, `@Past` for date of birth).
6. **RFC 7807 ProblemDetail**: Unified error response format for all 4xx/5xx responses with `status`, `type`, `title`, `detail`, `instance`, and `timestamp`.

---

## 🧪 Comprehensive Test Suites (18 Test Classes)

All test suites use JUnit 5 Jupiter, Mockito, and MockMvc:

```bash
# Execute full test suite
mvn test
```

### 1. Service Layer Tests (`src/test/java/com/renteridee/service/`)
- **`AuthServiceTest`**: OTP send/verify, rate limiting, BCrypt login, registration with DL, token refresh.
- **`BookingServiceTest`**: Tariff calculation (duration, RSA fee, 18% GST), coupon deductions, Redis idempotency caching, ride pass lookup.
- **`PaymentServiceTest`**: NPCI UPI QR code generation, GPay/PhonePe/Paytm intent links, UTR verification, webhook HMAC handling, receipt generation.
- **`UserServiceTest`**: Profile queries, field updates, immutable KYC field protection (403), S3 avatar upload & removal.
- **`VehicleServiceTest`**: Specification-based filtering (type, brand, category, search), detail lookups.
- **`BrandServiceTest`**: Brands listing, vehicle count computation, slug lookup.
- **`OfferServiceTest`**: Flat and percentage discount algorithms, bike/car category restrictions, minimum duration checks.

### 2. Security & Rate Limiting Tests (`src/test/java/com/renteridee/security/`)
- **`JwtTokenProviderTest`**: Token creation, claims extraction (userId, email, roles), validation, and expiration.
- **`JwtAuthFilterTest`**: Authentication token extraction, security context population, anonymous fallback.
- **`RateLimiterServiceTest`**: Redis token bucket rate limiting (window expiry, max request thresholding).

### 3. REST Controller Tests (`src/test/java/com/renteridee/controller/`)
- **`AuthControllerTest`**, **`BookingControllerTest`**, **`PaymentControllerTest`**, **`UserControllerTest`**, **`VehicleControllerTest`**, **`BrandControllerTest`**, **`OfferControllerTest`**: MockMvc standalone tests validating route bindings, HTTP status codes, request serialization, and header processing.

### 4. Exception Handling Tests (`src/test/java/com/renteridee/exception/`)
- **`GlobalExceptionHandlerTest`**: Verification of RFC 7807 `ProblemDetail` responses for 400, 401, 402, 403, 404, 409, 429, and 500 status codes.
