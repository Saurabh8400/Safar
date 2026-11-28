package com.example.safar.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class AvailabilityRequest {

    @NotNull(message = "available is required (true or false)")
    private Boolean available;
}
