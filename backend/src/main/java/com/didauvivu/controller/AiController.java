package com.didauvivu.controller;

import com.didauvivu.dto.ai.ChatMessageResponse;
import com.didauvivu.dto.ai.ChatRequest;
import com.didauvivu.dto.ai.GenerateItineraryRequest;
import com.didauvivu.dto.trip.TripDetailResponse;
import com.didauvivu.service.AiService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/generate-itinerary")
    public ResponseEntity<TripDetailResponse> generateItinerary(
            Authentication authentication,
            @Valid @RequestBody GenerateItineraryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(aiService.generateItinerary(authentication.getName(), request));
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatMessageResponse> chat(
            Authentication authentication,
            @Valid @RequestBody ChatRequest request) {
        return ResponseEntity.ok(aiService.chat(authentication.getName(), request));
    }

    @GetMapping("/chat")
    public ResponseEntity<List<ChatMessageResponse>> history(
            Authentication authentication,
            @RequestParam(required = false) Long tripId) {
        return ResponseEntity.ok(aiService.getChatHistory(authentication.getName(), tripId));
    }
}
