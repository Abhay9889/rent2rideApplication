package com.renteridee.dto.user;

import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequest {
    @Size(max = 100)
    private String fullName;

    @Past
    private LocalDate dob;

    @Pattern(regexp = "^[6-9]\\d{9}$")
    private String phone;

    @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "Invalid email format")
    private String email;

    @Size(max = 50)
    private String cityHub;

    @Size(max = 500)
    private String address;

    @Pattern(regexp = "^[6-9]\\d{9}$")
    private String emergencyContact;

    private String licenseNumber;
    private String aadhaarMasked;
}
