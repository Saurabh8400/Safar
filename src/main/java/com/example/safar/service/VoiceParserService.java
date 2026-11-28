package com.example.safar.service;

import com.example.safar.dto.request.VoiceRequest;
import com.example.safar.dto.response.VoiceParseResponse;
import com.example.safar.repository.LocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VoiceParserService {

    private final LocationRepository locationRepository;
    private final VoiceCommandParser parser = new VoiceCommandParser();

    // Only UNDERSTANDS the sentence. It never books anything:
    // the user must confirm first, then the normal booking API is used.
    @Transactional(readOnly = true)
    public VoiceParseResponse parse(VoiceRequest request) {
        return parser.parse(request.getText(), request.getPickup(), locationRepository.findAll(),
                Boolean.TRUE.equals(request.getPickupProvided()));
    }
}
