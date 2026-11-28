package com.example.safar.service;

import com.example.safar.dto.response.VoiceParseResponse;
import com.example.safar.model.Location;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Plain unit test: no Spring, no database, runs in milliseconds
class VoiceCommandParserTest {

    private final VoiceCommandParser parser = new VoiceCommandParser();

    private final List<Location> locations = List.of(
            place("Charbagh Railway Station", 26.8318, 80.9232,
                    "charbagh railway station,charbagh station,charbagh,चारबाग रेलवे स्टेशन,चारबाग"),
            place("Amausi Airport", 26.7606, 80.8893,
                    "amausi airport,lucknow airport,airport,अमौसी एयरपोर्ट,अमौसी"),
            place("Hazratganj", 26.8500, 80.9400, "hazratganj,hazrat ganj,हजरतगंज"),
            place("Alambagh Bus Station", 26.8100, 80.9060, "alambagh bus station,alambagh,आलमबाग"));

    private Location place(String name, double lat, double lng, String aliases) {
        return Location.builder().name(name).latitude(lat).longitude(lng).aliases(aliases).build();
    }

    @Test
    void hinglishWithBothPlaces() {
        VoiceParseResponse r = parser.parse("charbagh se airport jana hai", null, locations);
        assertTrue(r.isUnderstood());
        assertEquals("Charbagh Railway Station", r.getPickup());
        assertEquals("Amausi Airport", r.getDestination());
        assertTrue(r.getTripDistanceKm() > 8 && r.getTripDistanceKm() < 15);
    }

    @Test
    void devanagariInput() {
        VoiceParseResponse r = parser.parse("चारबाग से अमौसी जाना है", null, locations);
        assertTrue(r.isUnderstood());
        assertEquals("Charbagh Railway Station", r.getPickup());
        assertEquals("Amausi Airport", r.getDestination());
    }

    @Test
    void englishDestinationOnlyUsesSelectedPickup() {
        VoiceParseResponse r = parser.parse("take me to Hazratganj", "Alambagh Bus Station", locations);
        assertTrue(r.isUnderstood());
        assertEquals("Alambagh Bus Station", r.getPickup());
        assertEquals("Hazratganj", r.getDestination());
    }

    @Test
    void reversedEnglishOrder() {
        VoiceParseResponse r = parser.parse("book a cab to Hazratganj from Alambagh", null, locations);
        assertTrue(r.isUnderstood());
        assertEquals("Alambagh Bus Station", r.getPickup());
        assertEquals("Hazratganj", r.getDestination());
    }

    @Test
    void destinationOnlyWithoutPickupAsksForPickup() {
        VoiceParseResponse r = parser.parse("mujhe airport jana hai", null, locations);
        assertFalse(r.isUnderstood());
        assertTrue(r.getMessage().contains("pick you up"));
    }

    @Test
    void unknownPlaceIsNotUnderstood() {
        VoiceParseResponse r = parser.parse("mujhe moon jana hai", null, locations);
        assertFalse(r.isUnderstood());
    }

    @Test
    void samePlaceIsRejected() {
        VoiceParseResponse r = parser.parse("airport jana hai", "Amausi Airport", locations);
        assertFalse(r.isUnderstood());
    }

    @Test
    void gpsPickupNeedsOnlyADestination() {
        VoiceParseResponse r = parser.parse("mujhe airport jana hai", null, locations, true);
        assertTrue(r.isUnderstood());
        assertEquals("Amausi Airport", r.getDestination());
        assertEquals(null, r.getPickup());
    }

    @Test
    void gpsPickupStillFailsWhenNoPlaceIsHeard() {
        VoiceParseResponse r = parser.parse("mujhe moon jana hai", null, locations, true);
        assertFalse(r.isUnderstood());
    }
}
