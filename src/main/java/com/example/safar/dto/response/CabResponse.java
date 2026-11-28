package com.example.safar.dto.response;

import com.example.safar.enums.VehicleType;
import lombok.*;

import java.time.LocalDateTime;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class CabResponse {
    private VehicleType vehicleType;
    private String cabNumber;
    private String cabModel;
    private boolean available;
    private Double latitude;
    private Double longitude;
    private String locationLabel;
    private LocalDateTime locationUpdatedAt;
    private DriverResponse driver;
}
