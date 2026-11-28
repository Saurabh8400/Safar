package com.example.safar.controller;

import com.example.safar.service.LocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/location")
@RequiredArgsConstructor
public class LocationController {

    private final LocationService locationService;

    @GetMapping("/all")
    public List<String> getAllLocations() {
        return locationService.getAllNames();
    }
}
