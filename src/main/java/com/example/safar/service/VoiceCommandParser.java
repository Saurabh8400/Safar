package com.example.safar.service;

import com.example.safar.dto.response.VoiceParseResponse;
import com.example.safar.model.Location;
import com.example.safar.util.GeoUtil;

import java.util.*;

/**
 * Turns a spoken sentence into pickup + destination.
 *
 * Idea: instead of guessing grammar, look for KNOWN places inside the sentence
 * (by their aliases) and then decide which one is the pickup and which is the
 * destination from small hints such as "from" / "se". This works for English,
 * Hinglish ("charbagh se airport jana hai") and Devanagari.
 */
public class VoiceCommandParser {

    private record Match(Location location, int start, int end) {
    }

    public VoiceParseResponse parse(String text, String selectedPickup, List<Location> locations) {
        return parse(text, selectedPickup, locations, false);
    }

    // pickupProvided = the rider already shared a GPS location, so only a destination is needed
    public VoiceParseResponse parse(String text, String selectedPickup, List<Location> locations,
                                    boolean pickupProvided) {
        String spoken = normalize(text);
        List<Match> matches = findMatches(spoken, locations);

        Location pickup = null;
        Location destination = null;

        if (matches.size() >= 2) {
            Match first = matches.get(0);
            Match second = matches.get(1);
            // "to Hazratganj from Alambagh": the SECOND place carries the pickup hint
            if (isPickupMarked(spoken, second) && !isPickupMarked(spoken, first)) {
                pickup = second.location();
                destination = first.location();
            } else {
                pickup = first.location();
                destination = second.location();
            }
        } else if (matches.size() == 1) {
            Match only = matches.get(0);
            if (isPickupMarked(spoken, only)) {
                pickup = only.location();
            } else {
                destination = only.location();
            }
        }

        // Fall back to the pickup chosen in the app
        if (pickup == null && selectedPickup != null && !selectedPickup.isBlank()) {
            pickup = findByName(locations, selectedPickup);
        }

        if (matches.isEmpty()) {
            return fail("Sorry, I could not find a known place in: \"" + text.trim()
                    + "\". Please try again or choose from the list.");
        }
        if (destination == null) {
            return fail("Where do you want to go? (Kahan jana hai?)");
        }
        if (pickup == null && pickupProvided) {
            // Pickup comes from the rider's GPS, so the destination is all we need
            return VoiceParseResponse.builder()
                    .understood(true)
                    .destination(destination.getName())
                    .message("Destination: " + destination.getName() + ". Now choose your ride.")
                    .build();
        }
        if (pickup == null) {
            return fail("Where should we pick you up? Please choose a pickup location.");
        }
        if (pickup == destination) {
            return fail("Pickup and destination are the same place.");
        }

        double km = GeoUtil.round1(GeoUtil.roadKm(
                pickup.getLatitude(), pickup.getLongitude(), destination.getLatitude(), destination.getLongitude()));
        String message = String.format(Locale.ROOT,
                "Pickup: %s. Destination: %s. About %.1f km. Now choose your ride.",
                pickup.getName(), destination.getName(), km);

        return VoiceParseResponse.builder()
                .understood(true)
                .pickup(pickup.getName())
                .destination(destination.getName())
                .tripDistanceKm(km)
                .message(message)
                .build();
    }

    private VoiceParseResponse fail(String message) {
        return VoiceParseResponse.builder().understood(false).message(message).build();
    }

    private String normalize(String text) {
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[.,!?\u0964\"]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    // Finds every known place mentioned in the sentence, ordered by position
    private List<Match> findMatches(String spoken, List<Location> locations) {
        record Alias(Location location, String text) {
        }

        List<Alias> aliases = new ArrayList<>();
        for (Location location : locations) {
            aliases.add(new Alias(location, location.getName().toLowerCase(Locale.ROOT)));
            if (location.getAliases() != null) {
                for (String alias : location.getAliases().split(",")) {
                    String cleaned = alias.trim().toLowerCase(Locale.ROOT);
                    if (!cleaned.isEmpty()) {
                        aliases.add(new Alias(location, cleaned));
                    }
                }
            }
        }
        // Longest first, so "gomti nagar" wins over a shorter alias
        aliases.sort((a, b) -> b.text().length() - a.text().length());

        StringBuilder masked = new StringBuilder(spoken);
        Set<Location> alreadyMatched = new HashSet<>();
        List<Match> matches = new ArrayList<>();

        for (Alias alias : aliases) {
            if (alreadyMatched.contains(alias.location())) {
                continue;
            }
            int index = masked.indexOf(alias.text());
            if (index >= 0) {
                int end = index + alias.text().length();
                matches.add(new Match(alias.location(), index, end));
                alreadyMatched.add(alias.location());
                // Hide the matched words so another place cannot match inside them
                masked.replace(index, end, "#".repeat(alias.text().length()));
            }
        }
        matches.sort(Comparator.comparingInt(Match::start));
        return matches;
    }

    // "from X" (English) or "X se" (Hindi, Roman or Devanagari) marks X as the pickup
    private boolean isPickupMarked(String spoken, Match match) {
        String before = spoken.substring(0, match.start()).trim();
        String after = spoken.substring(match.end()).trim();
        return before.endsWith("from")
                || after.equals("se") || after.startsWith("se ")
                || after.equals("\u0938\u0947") || after.startsWith("\u0938\u0947 ");
    }

    private Location findByName(List<Location> locations, String name) {
        for (Location location : locations) {
            if (location.getName().equalsIgnoreCase(name.trim())) {
                return location;
            }
        }
        return null;
    }
}
