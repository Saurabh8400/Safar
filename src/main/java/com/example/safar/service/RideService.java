package com.example.safar.service;

import com.example.safar.dto.request.RideOptionsRequest;
import com.example.safar.dto.response.RideOptionsResponse;
import com.example.safar.dto.response.VehicleOptionResponse;
import com.example.safar.enums.Role;
import com.example.safar.enums.VehicleType;
import com.example.safar.model.UserAccount;
import com.example.safar.util.GeoUtil;
import com.example.safar.util.RoleGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RideService {

    private final RouteService routeService;
    private final DispatchService dispatchService;

    // The "choose your ride" screen: fare and nearest vehicle for Cab, Auto and Bike
    @Transactional(readOnly = true)
    public RideOptionsResponse getOptions(RideOptionsRequest request, UserAccount account) {
        RoleGuard.require(account, Role.RIDER);

        RouteService.Route route = routeService.resolve(
                request.getPickup(), request.getPickupLat(), request.getPickupLng(), request.getDestination());

        List<VehicleOptionResponse> options = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            List<DispatchService.Candidate> near =
                    dispatchService.findCandidates(type, route.pickupLat(), route.pickupLng(), Set.of());
            boolean any = !near.isEmpty();
            options.add(VehicleOptionResponse.builder()
                    .vehicleType(type)
                    .label(type.getLabel())
                    .seats(type.getSeats())
                    .fare(type.fareFor(route.distanceKm()))
                    .available(any)
                    .nearbyCount(near.size())
                    .nearestKm(any ? GeoUtil.round1(near.get(0).distanceKm()) : null)
                    .etaMinutes(any ? GeoUtil.etaMinutes(near.get(0).distanceKm()) : null)
                    .build());
        }

        return RideOptionsResponse.builder()
                .pickup(route.pickupLabel())
                .pickupLat(route.pickupLat())
                .pickupLng(route.pickupLng())
                .destination(route.destinationLabel())
                .destLat(route.destLat())
                .destLng(route.destLng())
                .distanceKm(GeoUtil.round1(route.distanceKm()))
                .options(options)
                .build();
    }
}
