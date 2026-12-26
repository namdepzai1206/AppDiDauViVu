package com.didauvivu.service;

import com.didauvivu.dto.trip.CreateItineraryItemRequest;
import com.didauvivu.dto.trip.ItineraryItemResponse;
import com.didauvivu.dto.trip.TripDetailResponse;
import com.didauvivu.dto.trip.TripEventDto;
import com.didauvivu.dto.trip.TripSummaryResponse;
import com.didauvivu.entity.ItineraryItemEntity;
import com.didauvivu.entity.TripEntity;
import com.didauvivu.entity.TripMemberEntity;
import com.didauvivu.entity.UserEntity;
import com.didauvivu.repository.ItineraryItemRepository;
import com.didauvivu.repository.TripMemberRepository;
import com.didauvivu.repository.TripRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TripService {

    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final ItineraryItemRepository itineraryItemRepository;
    private final AuthService authService;
    private final SimpMessagingTemplate messagingTemplate;

    public TripService(
            TripRepository tripRepository,
            TripMemberRepository tripMemberRepository,
            ItineraryItemRepository itineraryItemRepository,
            AuthService authService,
            SimpMessagingTemplate messagingTemplate) {
        this.tripRepository = tripRepository;
        this.tripMemberRepository = tripMemberRepository;
        this.itineraryItemRepository = itineraryItemRepository;
        this.authService = authService;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional(readOnly = true)
    public List<TripSummaryResponse> listMyTrips(String email) {
        UserEntity user = authService.getByEmail(email);
        return tripRepository.findAllByMemberUserId(user.getId()).stream()
                .map(TripSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TripDetailResponse getTripDetail(String email, Long tripId) {
        UserEntity user = authService.getByEmail(email);
        TripMemberEntity member = requireMember(tripId, user.getId());
        TripEntity trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new EntityNotFoundException("Trip not found"));
        List<ItineraryItemResponse> items = itineraryItemRepository
                .findByTripIdOrderByDayNumberAscSortOrderAsc(tripId).stream()
                .map(ItineraryItemResponse::from)
                .toList();
        return TripDetailResponse.of(trip, member.getRole(), items);
    }

    @Transactional
    public TripDetailResponse joinTrip(String email, String inviteCode) {
        UserEntity user = authService.getByEmail(email);
        TripEntity trip = tripRepository.findByInviteCode(inviteCode.trim().toUpperCase())
                .orElseThrow(() -> new EntityNotFoundException("Invalid invite code"));

        TripMemberEntity member = tripMemberRepository.findByTripIdAndUserId(trip.getId(), user.getId())
                .orElseGet(() -> {
                    TripMemberEntity m = new TripMemberEntity();
                    m.setTripId(trip.getId());
                    m.setUserId(user.getId());
                    m.setRole("MEMBER");
                    return tripMemberRepository.save(m);
                });

        List<ItineraryItemResponse> items = itineraryItemRepository
                .findByTripIdOrderByDayNumberAscSortOrderAsc(trip.getId()).stream()
                .map(ItineraryItemResponse::from)
                .toList();
        return TripDetailResponse.of(trip, member.getRole(), items);
    }

    @Transactional
    public void deleteTrip(String email, Long tripId) {
        UserEntity user = authService.getByEmail(email);
        TripMemberEntity member = requireMember(tripId, user.getId());
        if (!"OWNER".equals(member.getRole())) {
            throw new AccessDeniedException("Only trip owner can delete this trip");
        }
        tripRepository.deleteById(tripId);
    }

    @Transactional
    public ItineraryItemResponse addItineraryItem(String email, Long tripId, CreateItineraryItemRequest req) {
        UserEntity user = authService.getByEmail(email);
        requireMember(tripId, user.getId());
        TripEntity trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new EntityNotFoundException("Trip not found"));

        int nextOrder = itineraryItemRepository.findByTripIdOrderByDayNumberAscSortOrderAsc(tripId).size() + 1;
        ItineraryItemEntity item = new ItineraryItemEntity();
        item.setTripId(trip.getId());
        item.setDayNumber(req.dayNumber());
        item.setTimeSlot(req.timeSlot());
        item.setPlaceName(req.placeName().trim());
        item.setDescription(req.description());
        item.setAddress(req.address());
        item.setLatitude(req.latitude());
        item.setLongitude(req.longitude());
        item.setEstimatedCost(req.estimatedCost() != null ? req.estimatedCost() : BigDecimal.ZERO);
        item.setSortOrder(nextOrder);

        ItineraryItemResponse saved = ItineraryItemResponse.from(itineraryItemRepository.save(item));
        broadcastTripEvent(tripId, "ITINERARY_UPDATED");
        return saved;
    }

    @Transactional
    public ItineraryItemResponse updateItineraryItem(String email, Long tripId, Long itemId, CreateItineraryItemRequest req) {
        UserEntity user = authService.getByEmail(email);
        requireMember(tripId, user.getId());

        ItineraryItemEntity item = itineraryItemRepository.findById(itemId)
                .filter(i -> i.getTripId().equals(tripId))
                .orElseThrow(() -> new EntityNotFoundException("Itinerary item not found"));

        item.setDayNumber(req.dayNumber());
        item.setTimeSlot(req.timeSlot());
        item.setPlaceName(req.placeName().trim());
        item.setDescription(req.description());
        item.setAddress(req.address());
        item.setLatitude(req.latitude());
        item.setLongitude(req.longitude());
        item.setEstimatedCost(req.estimatedCost() != null ? req.estimatedCost() : BigDecimal.ZERO);

        ItineraryItemResponse saved = ItineraryItemResponse.from(itineraryItemRepository.save(item));
        broadcastTripEvent(tripId, "ITINERARY_UPDATED");
        return saved;
    }

    @Transactional
    public void deleteItineraryItem(String email, Long tripId, Long itemId) {
        UserEntity user = authService.getByEmail(email);
        requireMember(tripId, user.getId());

        ItineraryItemEntity item = itineraryItemRepository.findById(itemId)
                .filter(i -> i.getTripId().equals(tripId))
                .orElseThrow(() -> new EntityNotFoundException("Itinerary item not found"));

        itineraryItemRepository.delete(item);
        broadcastTripEvent(tripId, "ITINERARY_UPDATED");
    }

    public TripMemberEntity requireMember(Long tripId, Long userId) {
        return tripMemberRepository.findByTripIdAndUserId(tripId, userId)
                .orElseThrow(() -> new AccessDeniedException("Not a member of this trip"));
    }

    public void broadcastTripEvent(Long tripId, String eventType) {
        messagingTemplate.convertAndSend("/topic/trips/" + tripId, TripEventDto.of(eventType, tripId));
    }
}
