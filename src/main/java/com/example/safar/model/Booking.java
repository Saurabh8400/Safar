package com.example.safar.model;

import com.example.safar.enums.TripStatus;
import com.example.safar.enums.VehicleType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@Entity
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int bookingId;

    @Enumerated(EnumType.STRING)
    private VehicleType vehicleType;

    private String pickup;
    private double pickupLat;
    private double pickupLng;

    private String destination;
    private double destLat;
    private double destLng;

    private double tripDistanceKm;
    private double billAmount;

    @Enumerated(EnumType.STRING)
    private TripStatus tripStatus;

    // 4-digit PIN the rider tells the driver to start the ride
    private String startPin;
    private int pinAttempts;

    @CreationTimestamp
    private LocalDateTime bookedAt;

    @UpdateTimestamp
    private LocalDateTime lastUpdatedAt;

    private LocalDateTime searchStartedAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    @ManyToOne
    @JoinColumn(name = "customer_id")
    private Customer customer;

    // The driver who accepted the ride
    @ManyToOne
    @JoinColumn(name = "driver_id")
    private Driver driver;

    // The driver who is currently being asked (while SEARCHING)
    @ManyToOne
    @JoinColumn(name = "offered_driver_id")
    private Driver offeredDriver;

    private LocalDateTime offerExpiresAt;

    // Drivers already asked (declined or did not answer), e.g. "3,7"
    @Column(length = 500)
    private String triedDriverIds;

    @Version
    private Long version;
}
