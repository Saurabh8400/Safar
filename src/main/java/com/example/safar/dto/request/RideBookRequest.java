package com.example.safar.dto.request;

import com.example.safar.enums.VehicleType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class RideBookRequest {

    private String pickup;
    private Double pickupLat;
    private Double pickupLng;

    @NotBlank(message = "Destination is required")
    private String destination;

    @NotNull(message = "Choose a ride type (CAB, AUTO or BIKE)")
    private VehicleType vehicleType;
}
