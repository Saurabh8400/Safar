package com.example.safar.util;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Picks the vehicles that can serve a pickup point, nearest first.
 * A vehicle is skipped when it was already asked, has no recent location,
 * or is too far away.
 */
public final class NearestRanker {

    public record Point(int id, Double lat, Double lng, LocalDateTime updatedAt) {
    }

    public record Hit(int id, double distanceKm) {
    }

    private NearestRanker() {
    }

    public static List<Hit> rank(List<Point> points, double toLat, double toLng,
                                 LocalDateTime freshAfter, double maxRadiusKm, Set<Integer> excludedIds) {
        List<Hit> hits = new ArrayList<>();
        for (Point p : points) {
            if (excludedIds.contains(p.id())) {
                continue;
            }
            if (p.lat() == null || p.lng() == null || p.updatedAt() == null) {
                continue;                                   // location never set
            }
            if (p.updatedAt().isBefore(freshAfter)) {
                continue;                                   // location too old (driver may have left)
            }
            double km = GeoUtil.roadKm(p.lat(), p.lng(), toLat, toLng);
            if (km > maxRadiusKm) {
                continue;
            }
            hits.add(new Hit(p.id(), km));
        }
        hits.sort(Comparator.comparingDouble(Hit::distanceKm));
        return hits;
    }
}
