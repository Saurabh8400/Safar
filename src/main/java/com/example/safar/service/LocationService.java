package com.example.safar.service;

import com.example.safar.model.Location;
import com.example.safar.repository.LocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LocationService {

    private final LocationRepository locationRepository;

    @Transactional(readOnly = true)
    public List<String> getAllNames() {
        return locationRepository.findAll().stream().map(Location::getName).toList();
    }
}
