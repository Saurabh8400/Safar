package com.example.safar.transformer;

import com.example.safar.dto.request.CabRequest;
import com.example.safar.dto.response.CabResponse;
import com.example.safar.model.Cab;
import com.example.safar.model.Driver;

public class CabTransformer {

    public static Cab cabRequestToCab(CabRequest request) {
        return Cab.builder()
                .vehicleType(request.getVehicleType())
                .cabNumber(request.getCabNumber())
                .cabModel(request.getCabModel())
                .available(false)          // a new vehicle starts offline until the driver sets a location
                .build();
    }

    public static CabResponse cabToCabResponse(Cab cab, Driver driver) {
        return CabResponse.builder()
                .vehicleType(cab.getVehicleType())
                .cabNumber(cab.getCabNumber())
                .cabModel(cab.getCabModel())
                .available(cab.isAvailable())
                .latitude(cab.getLatitude())
                .longitude(cab.getLongitude())
                .locationLabel(cab.getLocationLabel())
                .locationUpdatedAt(cab.getLocationUpdatedAt())
                .driver(DriverTransformer.driverToDriverResponse(driver))
                .build();
    }
}
