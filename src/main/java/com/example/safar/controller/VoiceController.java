package com.example.safar.controller;

import com.example.safar.dto.request.VoiceRequest;
import com.example.safar.dto.response.VoiceParseResponse;
import com.example.safar.service.VoiceParserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/voice")
@RequiredArgsConstructor
public class VoiceController {

    private final VoiceParserService voiceParserService;

    @PostMapping("/parse")
    public VoiceParseResponse parse(@Valid @RequestBody VoiceRequest request) {
        return voiceParserService.parse(request);
    }
}
