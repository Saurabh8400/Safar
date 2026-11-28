package com.example.safar.enums;

import java.util.List;

/**
 * Life of a ride:
 *
 *   SEARCHING -> ACCEPTED -> IN_PROGRESS -> COMPLETED
 *       |            |
 *       |            +--> CANCELLED (rider cancels, or driver cancels and the ride goes back to SEARCHING)
 *       +--> CANCELLED (rider cancels) / NO_DRIVER (nobody accepted in time)
 */
public enum TripStatus {
    SEARCHING,
    ACCEPTED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
    NO_DRIVER;

    // A rider can have only one of these at a time
    public static final List<TripStatus> ACTIVE = List.of(SEARCHING, ACCEPTED, IN_PROGRESS);

    // While a driver has one of these, the driver is busy
    public static final List<TripStatus> DRIVER_BUSY = List.of(ACCEPTED, IN_PROGRESS);
}
