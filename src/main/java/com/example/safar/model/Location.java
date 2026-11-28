package com.example.safar.model;

import jakarta.persistence.*;
import lombok.*;

/**
 * A known place that voice commands can refer to.
 * "aliases" holds comma-separated lowercase spellings people may say or that
 * speech recognition may return (English, Hinglish and Devanagari).
 */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@Entity
public class Location {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int locationId;

    @Column(unique = true)
    private String name;

    @Column(length = 500)
    private String aliases;

    private double latitude;
    private double longitude;
}
