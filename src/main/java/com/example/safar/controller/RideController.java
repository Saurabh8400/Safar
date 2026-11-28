package com.example.safar.controller;

import com.example.safar.config.AuthInterceptor;
import com.example.safar.dto.request.RideOptionsRequest;
import com.example.safar.dto.response.RideOptionsResponse;
import com.example.safar.model.UserAccount;
import com.example.safar.service.RideService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/ride")
@RequiredArgsConstructor
public class RideController {

    private final RideService rideService;

    // Fare, distance and nearest vehicle for Cab, Auto and Bike
    @PostMapping("/options")
    public RideOptionsResponse options(@Valid @RequestBody RideOptionsRequest request,
                                       @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return rideService.getOptions(request, account);
    }
}
