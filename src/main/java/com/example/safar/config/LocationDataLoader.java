package com.example.safar.config;

import com.example.safar.model.Location;
import com.example.safar.repository.LocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Adds a few Lucknow places on first start so voice booking works out of the box.
 * Coordinates are approximate - replace or extend them with exact values
 * from Google Maps.
 */
@Component
@RequiredArgsConstructor
public class LocationDataLoader implements CommandLineRunner {

    private final LocationRepository locationRepository;

    @Override
    public void run(String... args) {
        if (locationRepository.count() > 0) {
            return;
        }
        locationRepository.saveAll(List.of(
                place("Charbagh Railway Station", 26.8318, 80.9232,
                        "charbagh railway station,charbagh station,charbagh,char bagh,railway station,"
                                + "चारबाग रेलवे स्टेशन,चारबाग स्टेशन,चारबाग,रेलवे स्टेशन"),
                place("Hazratganj", 26.8500, 80.9400,
                        "hazratganj,hazrat ganj,हजरतगंज"),
                place("Amausi Airport", 26.7606, 80.8893,
                        "amausi airport,lucknow airport,chaudhary charan singh airport,airport,amausi,"
                                + "अमौसी एयरपोर्ट,एयरपोर्ट,अमौसी"),
                place("Gomti Nagar", 26.8560, 81.0060,
                        "gomti nagar,gomtinagar,गोमती नगर,गोमतीनगर"),
                place("Alambagh Bus Station", 26.8100, 80.9060,
                        "alambagh bus station,alambagh bus stand,alambagh,आलमबाग बस स्टेशन,आलमबाग"),
                place("Aminabad", 26.8450, 80.9250,
                        "aminabad,अमीनाबाद"),
                place("Lucknow University", 26.8620, 80.9250,
                        "lucknow university,लखनऊ विश्वविद्यालय")
        ));
    }

    private Location place(String name, double lat, double lng, String aliases) {
        return Location.builder().name(name).latitude(lat).longitude(lng).aliases(aliases).build();
    }
}
