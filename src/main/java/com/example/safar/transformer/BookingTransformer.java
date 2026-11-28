package com.example.safar.transformer;

import com.example.safar.dto.response.BookingResponse;
import com.example.safar.enums.Role;
import com.example.safar.enums.TripStatus;
import com.example.safar.model.Booking;
import com.example.safar.model.Cab;
import com.example.safar.model.Driver;
import com.example.safar.util.GeoUtil;

import java.time.Duration;
import java.time.LocalDateTime;

public class BookingTransformer {

    // The response depends on WHO is looking: the PIN is for the rider only
    public static BookingResponse toResponse(Booking b, Role viewer) {
        LocalDateTime now = LocalDateTime.now();

        BookingResponse.BookingResponseBuilder out = BookingResponse.builder()
                .bookingId(b.getBookingId())
                .tripStatus(b.getTripStatus())
                .vehicleType(b.getVehicleType())
                .pickup(b.getPickup())
                .pickupLat(b.getPickupLat())
                .pickupLng(b.getPickupLng())
                .destination(b.getDestination())
                .destLat(b.getDestLat())
                .destLng(b.getDestLng())
                .tripDistanceKm(b.getTripDistanceKm())
                .billAmount(b.getBillAmount())
                .bookedAt(b.getBookedAt())
                .lastUpdatedAt(b.getLastUpdatedAt())
                .riderName(b.getCustomer().getName());

        if (b.getTripStatus() == TripStatus.SEARCHING) {
            if (b.getSearchStartedAt() != null) {
                out.searchingSeconds((int) Math.max(0, Duration.between(b.getSearchStartedAt(), now).getSeconds()));
            }
            if (b.getOfferedDriver() != null && b.getOfferExpiresAt() != null) {
                out.offerSecondsLeft((int) Math.max(0, Duration.between(now, b.getOfferExpiresAt()).getSeconds()));
            }
        }

        // Assigned driver (visible to both sides once the ride is accepted)
        Driver assigned = b.getDriver();
        if (assigned != null && assigned.getCab() != null) {
            Cab cab = assigned.getCab();
            out.driverName(assigned.getName())
                    .vehicleNumber(cab.getCabNumber())
                    .vehicleModel(cab.getCabModel());
            if (cab.getLatitude() != null && cab.getLongitude() != null) {
                out.driverLat(cab.getLatitude()).driverLng(cab.getLongitude());
                if (b.getTripStatus() == TripStatus.ACCEPTED) {
                    addDistanceToPickup(out, b, cab);
                }
            }
        }

        // A driver looking at an offer sees how far the pickup is from them
        if (viewer == Role.DRIVER && b.getTripStatus() == TripStatus.SEARCHING && b.getOfferedDriver() != null) {
            Cab cab = b.getOfferedDriver().getCab();
            if (cab != null && cab.getLatitude() != null && cab.getLongitude() != null) {
                addDistanceToPickup(out, b, cab);
            }
        }

        boolean pinVisible = b.getTripStatus() == TripStatus.ACCEPTED || b.getTripStatus() == TripStatus.IN_PROGRESS;
        if (viewer == Role.RIDER && pinVisible) {
            out.startPin(b.getStartPin());
        }
        return out.build();
    }

    private static void addDistanceToPickup(BookingResponse.BookingResponseBuilder out, Booking b, Cab cab) {
        double km = GeoUtil.roadKm(cab.getLatitude(), cab.getLongitude(), b.getPickupLat(), b.getPickupLng());
        out.driverToPickupKm(GeoUtil.round1(km)).driverEtaMinutes(GeoUtil.etaMinutes(km));
    }
}
