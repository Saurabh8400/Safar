package com.example.safar.model;

import com.example.safar.enums.VehicleType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A driver's vehicle (cab, auto or bike) together with its last known position. */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@Entity
public class Cab {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int cabId;

    @Enumerated(EnumType.STRING)
    private VehicleType vehicleType;

    private String cabNumber;
    private String cabModel;

    // true = online and free. false = offline, or busy with a ride.
    private boolean available;

    // Last known position (GPS or a chosen place)
    private Double latitude;
    private Double longitude;
    private String locationLabel;
    private LocalDateTime locationUpdatedAt;

    // Optimistic locking: two requests can never both change the same cab silently
    @Version
    private Long version;
}
