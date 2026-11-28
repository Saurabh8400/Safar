package com.example.safar.service;

import com.example.safar.exception.BadRequestException;
import com.example.safar.model.Location;
import com.example.safar.repository.LocationRepository;
import com.example.safar.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Turns "pickup + destination" (place names and/or GPS) into coordinates and a distance. */
@Service
@RequiredArgsConstructor
public class RouteService {

    private final LocationRepository locationRepository;

    public record Route(String pickupLabel, double pickupLat, double pickupLng,
                        String destinationLabel, double destLat, double destLng,
                        double distanceKm) {
    }

    @Transactional(readOnly = true)
    public Route resolve(String pickupName, Double pickupLat, Double pickupLng, String destinationName) {
        Location destination = findPlace(destinationName, "destination");

        String pickupLabel;
        double fromLat;
        double fromLng;
        if (pickupLat != null && pickupLng != null) {
            if (pickupLat < -90 || pickupLat > 90 || pickupLng < -180 || pickupLng > 180) {
                throw new BadRequestException("Your location is not valid");
            }
            fromLat = pickupLat;
            fromLng = pickupLng;
            pickupLabel = labelForGps(fromLat, fromLng);
        } else {
            if (pickupName == null || pickupName.isBlank()) {
                throw new BadRequestException("Choose a pickup place or share your location");
            }
            Location pickup = findPlace(pickupName, "pickup");
            fromLat = pickup.getLatitude();
            fromLng = pickup.getLongitude();
            pickupLabel = pickup.getName();
        }

        double km = GeoUtil.roadKm(fromLat, fromLng, destination.getLatitude(), destination.getLongitude());
        if (km < 0.3) {
            throw new BadRequestException("Pickup and destination are too close for a ride");
        }
        return new Route(pickupLabel, fromLat, fromLng,
                destination.getName(), destination.getLatitude(), destination.getLongitude(), km);
    }

    private Location findPlace(String name, String what) {
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Please choose a " + what);
        }
        return locationRepository.findByNameIgnoreCase(name.trim())
                .orElseThrow(() -> new BadRequestException("Unknown " + what + ": " + name));
    }

    // "Near Hazratganj" when a known place is close, otherwise a generic label
    private String labelForGps(double lat, double lng) {
        Location nearest = null;
        double best = Double.MAX_VALUE;
        for (Location place : locationRepository.findAll()) {
            double d = GeoUtil.haversineKm(lat, lng, place.getLatitude(), place.getLongitude());
            if (d < best) {
                best = d;
                nearest = place;
            }
        }
        return (nearest != null && best <= 3.0) ? "Near " + nearest.getName() : "My current location";
    }
}
