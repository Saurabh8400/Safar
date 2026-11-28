package com.example.safar.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehicleTypeTest {

    @Test
    void fareIsBasePlusRatePerKm() {
        assertEquals(30 + 12 * 10, VehicleType.CAB.fareFor(10));    // 150
        assertEquals(20 + 9 * 10, VehicleType.AUTO.fareFor(10));    // 110
        assertEquals(15 + 6 * 10, VehicleType.BIKE.fareFor(10));    // 75
    }

    @Test
    void bikeIsCheapestAndCabIsDearest() {
        double km = 8.4;
        assertTrue(VehicleType.BIKE.fareFor(km) < VehicleType.AUTO.fareFor(km));
        assertTrue(VehicleType.AUTO.fareFor(km) < VehicleType.CAB.fareFor(km));
    }

    @Test
    void seatsMakeSense() {
        assertEquals(4, VehicleType.CAB.getSeats());
        assertEquals(1, VehicleType.BIKE.getSeats());
    }
}
