package com.didauvivu.controller;

import com.didauvivu.dto.trip.CreateItineraryItemRequest;
import com.didauvivu.dto.trip.ItineraryItemResponse;
import com.didauvivu.dto.trip.JoinTripRequest;
import com.didauvivu.dto.trip.TripDetailResponse;
import com.didauvivu.dto.trip.TripSummaryResponse;
import com.didauvivu.service.TripService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/trips")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @GetMapping
    public ResponseEntity<List<TripSummaryResponse>> listMyTrips(Authentication authentication) {
        return ResponseEntity.ok(tripService.listMyTrips(authentication.getName()));
    }

    @GetMapping("/{tripId}")
    public ResponseEntity<TripDetailResponse> getTripDetail(
            Authentication authentication,
            @PathVariable Long tripId) {
        return ResponseEntity.ok(tripService.getTripDetail(authentication.getName(), tripId));
    }

    @PostMapping("/join")
    public ResponseEntity<TripDetailResponse> joinTrip(
            Authentication authentication,
            @Valid @RequestBody JoinTripRequest request) {
        return ResponseEntity.ok(tripService.joinTrip(authentication.getName(), request.inviteCode()));
    }

    @DeleteMapping("/{tripId}")
    public ResponseEntity<Void> deleteTrip(
            Authentication authentication,
            @PathVariable Long tripId) {
        tripService.deleteTrip(authentication.getName(), tripId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{tripId}/itinerary")
    public ResponseEntity<ItineraryItemResponse> addItineraryItem(
            Authentication authentication,
            @PathVariable Long tripId,
            @Valid @RequestBody CreateItineraryItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tripService.addItineraryItem(authentication.getName(), tripId, request));
    }

    @PutMapping("/{tripId}/itinerary/{itemId}")
    public ResponseEntity<ItineraryItemResponse> updateItineraryItem(
            Authentication authentication,
            @PathVariable Long tripId,
            @PathVariable Long itemId,
            @Valid @RequestBody CreateItineraryItemRequest request) {
        return ResponseEntity.ok(tripService.updateItineraryItem(authentication.getName(), tripId, itemId, request));
    }

    @DeleteMapping("/{tripId}/itinerary/{itemId}")
    public ResponseEntity<Void> deleteItineraryItem(
            Authentication authentication,
            @PathVariable Long tripId,
            @PathVariable Long itemId) {
        tripService.deleteItineraryItem(authentication.getName(), tripId, itemId);
        return ResponseEntity.noContent().build();
    }
}
