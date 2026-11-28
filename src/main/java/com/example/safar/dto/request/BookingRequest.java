package com.example.safar.dto.request;

import com.example.safar.enums.VehicleType;
import jakarta.validation.constraints.*;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class BookingRequest {

    @NotBlank(message = "Pickup location is required")
    private String pickup;

    @NotBlank(message = "Destination is required")
    private String destination;

    @Positive(message = "Trip distance must be greater than 0")
    private double tripDistanceKm;

    private VehicleType vehicleType;
}
