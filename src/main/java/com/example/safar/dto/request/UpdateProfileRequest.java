package com.example.safar.dto.request;

import com.example.safar.enums.Gender;
import jakarta.validation.constraints.*;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class UpdateProfileRequest {

    @NotBlank(message = "Name is required")
    private String name;

    @Min(value = 18, message = "You must be at least 18")
    @Max(value = 100, message = "Invalid age")
    private int age;

    // Required for riders, ignored for drivers
    private Gender gender;
}
