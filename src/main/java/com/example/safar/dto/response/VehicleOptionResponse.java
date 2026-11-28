package com.example.safar.dto.response;

import com.example.safar.enums.VehicleType;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class VehicleOptionResponse {
    private VehicleType vehicleType;
    private String label;
    private int seats;
    private int fare;
    private boolean available;
    private int nearbyCount;
    private Double nearestKm;
    private Integer etaMinutes;
}
