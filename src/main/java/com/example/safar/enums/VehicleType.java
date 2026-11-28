package com.example.safar.enums;

/**
 * The three kinds of ride a rider can choose.
 * Fares are set by the platform (upfront pricing): base fare + rate per km.
 */
public enum VehicleType {

    CAB("Cab", 30, 12, 4),
    AUTO("Auto", 20, 9, 3),
    BIKE("Bike", 15, 6, 1);

    private final String label;
    private final int baseFare;
    private final int perKmRate;
    private final int seats;

    VehicleType(String label, int baseFare, int perKmRate, int seats) {
        this.label = label;
        this.baseFare = baseFare;
        this.perKmRate = perKmRate;
        this.seats = seats;
    }

    public String getLabel() {
        return label;
    }

    public int getSeats() {
        return seats;
    }

    public int fareFor(double distanceKm) {
        return (int) Math.round(baseFare + perKmRate * distanceKm);
    }
}
