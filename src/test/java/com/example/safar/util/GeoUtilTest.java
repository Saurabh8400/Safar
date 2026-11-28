package com.example.safar.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoUtilTest {

    @Test
    void samePointIsZero() {
        assertTrue(GeoUtil.haversineKm(26.85, 80.94, 26.85, 80.94) < 0.001);
    }

    @Test
    void charbaghToAirportIsAboutEightToNineKmStraight() {
        double km = GeoUtil.haversineKm(26.8318, 80.9232, 26.7606, 80.8893);
        assertTrue(km > 8 && km < 9.5, "was " + km);
    }

    @Test
    void roadDistanceIsLongerThanStraightLine() {
        double straight = GeoUtil.haversineKm(26.8318, 80.9232, 26.7606, 80.8893);
        double road = GeoUtil.roadKm(26.8318, 80.9232, 26.7606, 80.8893);
        assertTrue(road > straight);
    }

    @Test
    void etaIsAtLeastOneMinuteAndGrowsWithDistance() {
        assertEquals(1, GeoUtil.etaMinutes(0.1));
        assertEquals(3, GeoUtil.etaMinutes(1.0));    // 1 km at 25 km/h = 2.4 min -> 3
        assertTrue(GeoUtil.etaMinutes(10) > GeoUtil.etaMinutes(2));
    }

    @Test
    void roundingKeepsOneDecimal() {
        assertEquals(1.2, GeoUtil.round1(1.2345));
    }
}
