package com.example.safar.dto.response;

import com.example.safar.enums.TripStatus;
import com.example.safar.enums.VehicleType;
import lombok.*;

import java.time.LocalDateTime;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class BookingResponse {
    private int bookingId;
    private TripStatus tripStatus;
    private VehicleType vehicleType;

    private String pickup;
    private double pickupLat;
    private double pickupLng;
    private String destination;
    private double destLat;
    private double destLng;

    private double tripDistanceKm;
    private double billAmount;

    private LocalDateTime bookedAt;
    private LocalDateTime lastUpdatedAt;

    // Seconds, computed by the server so the browser does not depend on clock/time zone
    private Integer searchingSeconds;
    private Integer offerSecondsLeft;

    private String riderName;

    // Filled once a driver accepted
    private String driverName;
    private String vehicleNumber;
    private String vehicleModel;
    private Double driverLat;
    private Double driverLng;
    private Double driverToPickupKm;
    private Integer driverEtaMinutes;

    // Only the RIDER receives this, and only after a driver accepted
    private String startPin;
}
