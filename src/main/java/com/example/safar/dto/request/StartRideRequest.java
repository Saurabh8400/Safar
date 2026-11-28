package com.example.safar.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class StartRideRequest {

    @NotBlank(message = "Enter the rider's PIN")
    @Pattern(regexp = "\\d{4}", message = "The PIN has 4 digits")
    private String pin;
}
