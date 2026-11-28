package com.example.safar.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class VoiceRequest {

    @NotBlank(message = "Text is required")
    private String text;

    // Optional: pickup chosen in the app (used when the user does not say one)
    private String pickup;

    // true when the rider already shared a GPS location, so no spoken pickup is needed
    private Boolean pickupProvided;
}
