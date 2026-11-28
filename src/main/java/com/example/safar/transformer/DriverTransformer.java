package com.example.safar.transformer;

import com.example.safar.dto.response.DriverResponse;
import com.example.safar.model.Driver;

public class DriverTransformer {

    public static DriverResponse driverToDriverResponse(Driver driver) {
        return DriverResponse.builder()
                .driverId(driver.getDriverId())
                .name(driver.getName())
                .age(driver.getAge())
                .emailId(driver.getEmailId())
                .build();
    }
}
