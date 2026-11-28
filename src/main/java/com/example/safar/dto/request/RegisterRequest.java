package com.example.safar.dto.request;

import com.example.safar.enums.Gender;
import com.example.safar.enums.Role;
import jakarta.validation.constraints.*;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class RegisterRequest {

    @NotBlank(message = "Name is required")
    private String name;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    // BCrypt only uses the first 72 bytes, so longer passwords are rejected
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
    private String password;

    @NotNull(message = "Role is required (RIDER or DRIVER)")
    private Role role;

    @Min(value = 18, message = "You must be at least 18")
    @Max(value = 100, message = "Invalid age")
    private int age;

    // Required for riders, ignored for drivers
    private Gender gender;
}
