package com.example.safar.util;

public final class GeoUtil {

    private static final double EARTH_RADIUS_KM = 6371.0;

    // A road is longer than the straight line between two points
    public static final double ROAD_FACTOR = 1.3;

    // Average city speed used for the "minutes away" estimate
    private static final double CITY_SPEED_KMH = 25.0;

    private GeoUtil() {
    }

    // Haversine formula: straight-line distance between two latitude/longitude points
    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(h));
    }

    // Estimated road distance (not rounded, so it can be used for ranking)
    public static double roadKm(double lat1, double lon1, double lat2, double lon2) {
        return haversineKm(lat1, lon1, lat2, lon2) * ROAD_FACTOR;
    }

    public static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    public static int etaMinutes(double roadKm) {
        return Math.max(1, (int) Math.ceil(roadKm / CITY_SPEED_KMH * 60.0));
    }
}
