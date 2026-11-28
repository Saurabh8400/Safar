package com.example.safar.service;

import com.example.safar.dto.request.CabRequest;
import com.example.safar.dto.request.UpdateLocationRequest;
import com.example.safar.dto.response.CabResponse;
import com.example.safar.enums.TripStatus;
import com.example.safar.exception.BadRequestException;
import com.example.safar.exception.CabNotFoundException;
import com.example.safar.exception.DriverNotFoundException;
import com.example.safar.model.Cab;
import com.example.safar.model.Driver;
import com.example.safar.model.Location;
import com.example.safar.repository.BookingRepository;
import com.example.safar.repository.CabRepository;
import com.example.safar.repository.DriverRepository;
import com.example.safar.repository.LocationRepository;
import com.example.safar.transformer.CabTransformer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CabService {

    // Label stored when the position comes from the phone's GPS
    public static final String GPS_LABEL = "My GPS location";

    private final DriverRepository driverRepository;
    private final CabRepository cabRepository;
    private final BookingRepository bookingRepository;
    private final LocationRepository locationRepository;

    @Transactional
    public CabResponse registerCab(CabRequest request, int driverId) {
        Driver driver = findDriver(driverId);

        if (driver.getCab() != null) {
            throw new BadRequestException("This driver already has a vehicle registered");
        }

        Cab cab = CabTransformer.cabRequestToCab(request);
        driver.setCab(cab);

        // cascade = ALL on Driver.cab saves the vehicle too
        Driver saved = driverRepository.save(driver);
        return CabTransformer.cabToCabResponse(saved.getCab(), saved);
    }

    @Transactional(readOnly = true)
    public CabResponse getMyCab(int driverId) {
        Driver driver = findDriver(driverId);
        return CabTransformer.cabToCabResponse(requireCab(driver), driver);
    }

    // Driver goes online (can receive ride requests) or offline
    @Transactional
    public CabResponse setAvailability(int driverId, boolean available) {
        Driver driver = findDriver(driverId);
        Cab cab = requireCab(driver);

        if (bookingRepository.existsByDriver_DriverIdAndTripStatusIn(driverId, TripStatus.DRIVER_BUSY)) {
            throw new BadRequestException("Finish your current ride before changing your status");
        }
        if (available && cab.getLatitude() == null) {
            throw new BadRequestException("Set your location before going online");
        }

        cab.setAvailable(available);
        if (available) {
            cab.setLocationUpdatedAt(LocalDateTime.now());   // going online counts as a fresh position
        }
        cabRepository.saveAndFlush(cab);
        return CabTransformer.cabToCabResponse(cab, driver);
    }

    @Transactional
    public CabResponse updateCab(int driverId, CabRequest request) {
        Driver driver = findDriver(driverId);
        Cab cab = requireCab(driver);

        cab.setVehicleType(request.getVehicleType());
        cab.setCabNumber(request.getCabNumber());
        cab.setCabModel(request.getCabModel());

        cabRepository.saveAndFlush(cab);
        return CabTransformer.cabToCabResponse(cab, driver);
    }

    // Driver sets where they are: a known place, or GPS coordinates
    @Transactional
    public CabResponse updateLocation(int driverId, UpdateLocationRequest request) {
        Driver driver = findDriver(driverId);
        Cab cab = requireCab(driver);

        if (request.getPlace() != null && !request.getPlace().isBlank()) {
            Location place = locationRepository.findByNameIgnoreCase(request.getPlace().trim())
                    .orElseThrow(() -> new BadRequestException("Unknown place: " + request.getPlace()));
            cab.setLatitude(place.getLatitude());
            cab.setLongitude(place.getLongitude());
            cab.setLocationLabel(place.getName());
        } else {
            Double lat = request.getLatitude();
            Double lng = request.getLongitude();
            if (lat == null || lng == null || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
                throw new BadRequestException("Send a valid latitude and longitude, or choose a place");
            }
            cab.setLatitude(lat);
            cab.setLongitude(lng);
            cab.setLocationLabel(GPS_LABEL);
        }
        cab.setLocationUpdatedAt(LocalDateTime.now());

        cabRepository.saveAndFlush(cab);
        return CabTransformer.cabToCabResponse(cab, driver);
    }

    // "I am still here": keeps the position fresh without changing it
    @Transactional
    public CabResponse heartbeat(int driverId) {
        Driver driver = findDriver(driverId);
        Cab cab = requireCab(driver);
        if (cab.getLatitude() != null) {
            cab.setLocationUpdatedAt(LocalDateTime.now());
            cabRepository.saveAndFlush(cab);
        }
        return CabTransformer.cabToCabResponse(cab, driver);
    }

    private Driver findDriver(int driverId) {
        return driverRepository.findById(driverId)
                .orElseThrow(() -> new DriverNotFoundException("Invalid driver ID"));
    }

    private Cab requireCab(Driver driver) {
        if (driver.getCab() == null) {
            throw new CabNotFoundException("No vehicle registered yet");
        }
        return driver.getCab();
    }
}
