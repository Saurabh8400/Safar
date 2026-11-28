package com.example.safar.service;

import com.example.safar.enums.TripStatus;
import com.example.safar.enums.VehicleType;
import com.example.safar.model.Booking;
import com.example.safar.model.Cab;
import com.example.safar.model.Driver;
import com.example.safar.repository.BookingRepository;
import com.example.safar.repository.DriverRepository;
import com.example.safar.util.NearestRanker;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/** Finds the nearest online vehicles for a pickup point. */
@Service
@RequiredArgsConstructor
public class DispatchService {

    public record Candidate(Driver driver, double distanceKm) {
    }

    private final DriverRepository driverRepository;
    private final BookingRepository bookingRepository;

    @Value("${safar.dispatch.max-radius-km:15}")
    private double maxRadiusKm;

    @Value("${safar.dispatch.location-max-age-minutes:3}")
    private long locationMaxAgeMinutes;

    /**
     * Online, free vehicles of the given type that have a recent location and are
     * within the search radius, nearest first. Drivers in excludedDriverIds are skipped
     * (already asked), and so are drivers who currently have an unanswered ride request.
     */
    @Transactional(readOnly = true)
    public List<Candidate> findCandidates(VehicleType type, double lat, double lng, Set<Integer> excludedDriverIds) {
        LocalDateTime now = LocalDateTime.now();

        Set<Integer> excluded = new HashSet<>(excludedDriverIds);
        for (Booking searching : bookingRepository.findByTripStatus(TripStatus.SEARCHING)) {
            boolean offerStillOpen = searching.getOfferedDriver() != null
                    && searching.getOfferExpiresAt() != null
                    && searching.getOfferExpiresAt().isAfter(now);
            if (offerStillOpen) {
                excluded.add(searching.getOfferedDriver().getDriverId());
            }
        }

        Map<Integer, Driver> byId = new HashMap<>();
        List<NearestRanker.Point> points = new ArrayList<>();
        for (Driver driver : driverRepository.findOnlineByVehicleType(type)) {
            Cab cab = driver.getCab();
            byId.put(driver.getDriverId(), driver);
            points.add(new NearestRanker.Point(driver.getDriverId(),
                    cab.getLatitude(), cab.getLongitude(), cab.getLocationUpdatedAt()));
        }

        List<Candidate> result = new ArrayList<>();
        for (NearestRanker.Hit hit : NearestRanker.rank(points, lat, lng,
                now.minusMinutes(locationMaxAgeMinutes), maxRadiusKm, excluded)) {
            result.add(new Candidate(byId.get(hit.id()), hit.distanceKm()));
        }
        return result;
    }
}
