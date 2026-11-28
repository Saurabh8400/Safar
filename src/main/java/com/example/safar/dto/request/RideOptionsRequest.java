package com.example.safar.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class RideOptionsRequest {

    // Pickup is either a known place name OR GPS coordinates
    private String pickup;
    private Double pickupLat;
    private Double pickupLng;

    @NotBlank(message = "Destination is required")
    private String destination;
}
