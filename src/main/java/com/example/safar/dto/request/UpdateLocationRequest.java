package com.example.safar.dto.request;

import lombok.*;

/** Send either a known place name, or GPS coordinates. */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class UpdateLocationRequest {
    private String place;
    private Double latitude;
    private Double longitude;
}
