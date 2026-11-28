package com.example.safar.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class NearestRankerTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 27, 12, 0);
    private final LocalDateTime fresh = now.minusMinutes(1);
    private final LocalDateTime freshAfter = now.minusMinutes(3);

    // Pickup: Hazratganj
    private static final double LAT = 26.8500;
    private static final double LNG = 80.9400;

    @Test
    void nearestComesFirst() {
        List<NearestRanker.Point> points = List.of(
                new NearestRanker.Point(1, 26.7606, 80.8893, fresh),    // airport, far
                new NearestRanker.Point(2, 26.8450, 80.9250, fresh),    // Aminabad, close
                new NearestRanker.Point(3, 26.8318, 80.9232, fresh));   // Charbagh, medium
        List<NearestRanker.Hit> hits = NearestRanker.rank(points, LAT, LNG, freshAfter, 50, Set.of());
        assertEquals(3, hits.size());
        assertEquals(2, hits.get(0).id());
        assertEquals(3, hits.get(1).id());
        assertEquals(1, hits.get(2).id());
    }

    @Test
    void excludedDriversAreSkipped() {
        List<NearestRanker.Point> points = List.of(
                new NearestRanker.Point(1, 26.8450, 80.9250, fresh),
                new NearestRanker.Point(2, 26.8318, 80.9232, fresh));
        List<NearestRanker.Hit> hits = NearestRanker.rank(points, LAT, LNG, freshAfter, 50, Set.of(1));
        assertEquals(1, hits.size());
        assertEquals(2, hits.get(0).id());
    }

    @Test
    void staleOrMissingLocationsAreSkipped() {
        List<NearestRanker.Point> points = List.of(
                new NearestRanker.Point(1, 26.8450, 80.9250, now.minusMinutes(10)),   // too old
                new NearestRanker.Point(2, null, null, fresh),                         // never set
                new NearestRanker.Point(3, 26.8318, 80.9232, fresh));
        List<NearestRanker.Hit> hits = NearestRanker.rank(points, LAT, LNG, freshAfter, 50, Set.of());
        assertEquals(1, hits.size());
        assertEquals(3, hits.get(0).id());
    }

    @Test
    void driversOutsideTheRadiusAreSkipped() {
        List<NearestRanker.Point> points = List.of(
                new NearestRanker.Point(1, 26.7606, 80.8893, fresh),   // about 14 km by road
                new NearestRanker.Point(2, 26.8450, 80.9250, fresh));  // about 2 km by road
        List<NearestRanker.Hit> hits = NearestRanker.rank(points, LAT, LNG, freshAfter, 5, Set.of());
        assertEquals(1, hits.size());
        assertEquals(2, hits.get(0).id());
    }

    @Test
    void noDriversGivesEmptyList() {
        assertTrue(NearestRanker.rank(List.of(), LAT, LNG, freshAfter, 15, Set.of()).isEmpty());
    }
}
