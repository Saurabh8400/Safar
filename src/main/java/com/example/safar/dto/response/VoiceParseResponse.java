package com.example.safar.dto.response;

import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class VoiceParseResponse {

    // true only when pickup, destination and distance are all known
    private boolean understood;
    private String pickup;
    private String destination;
    private double tripDistanceKm;
    // Text to show on screen and read aloud
    private String message;
}
