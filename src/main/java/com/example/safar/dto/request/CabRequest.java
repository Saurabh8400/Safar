package com.example.safar.dto.request;

import com.example.safar.enums.VehicleType;
import jakarta.validation.constraints.*;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class CabRequest {

    @NotNull(message = "Vehicle type is required (CAB, AUTO or BIKE)")
    private VehicleType vehicleType;

    @NotBlank(message = "Vehicle number is required")
    private String cabNumber;

    @NotBlank(message = "Vehicle model is required")
    private String cabModel;
}
