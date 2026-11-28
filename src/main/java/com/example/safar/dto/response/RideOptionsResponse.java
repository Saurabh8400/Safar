package com.example.safar.dto.response;

import lombok.*;

import java.util.List;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class RideOptionsResponse {
    private String pickup;
    private double pickupLat;
    private double pickupLng;
    private String destination;
    private double destLat;
    private double destLng;
    private double distanceKm;
    private List<VehicleOptionResponse> options;
}
