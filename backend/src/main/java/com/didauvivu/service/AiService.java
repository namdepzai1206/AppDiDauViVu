package com.didauvivu.service;

import com.didauvivu.dto.ai.AiItineraryPayload;
import com.didauvivu.dto.ai.ChatMessageResponse;
import com.didauvivu.dto.ai.ChatRequest;
import com.didauvivu.dto.ai.GenerateItineraryRequest;
import com.didauvivu.dto.trip.ItineraryItemResponse;
import com.didauvivu.dto.trip.TripDetailResponse;
import com.didauvivu.entity.ChatMessageEntity;
import com.didauvivu.entity.ItineraryItemEntity;
import com.didauvivu.entity.TripEntity;
import com.didauvivu.entity.TripMemberEntity;
import com.didauvivu.entity.UserEntity;
import com.didauvivu.repository.ChatMessageRepository;
import com.didauvivu.repository.ItineraryItemRepository;
import com.didauvivu.repository.TripMemberRepository;
import com.didauvivu.repository.TripRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AiService {

    private static final String INVITE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Set<String> VALID_SLOTS = Set.of("MORNING", "NOON", "AFTERNOON", "EVENING");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final GeminiClient geminiClient;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final AuthService authService;
    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final ItineraryItemRepository itineraryItemRepository;
    private final ChatMessageRepository chatMessageRepository;

    public AiService(
            GeminiClient geminiClient,
            ObjectMapper objectMapper,
            Validator validator,
            AuthService authService,
            TripRepository tripRepository,
            TripMemberRepository tripMemberRepository,
            ItineraryItemRepository itineraryItemRepository,
            ChatMessageRepository chatMessageRepository) {
        this.geminiClient = geminiClient;
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.authService = authService;
        this.tripRepository = tripRepository;
        this.tripMemberRepository = tripMemberRepository;
        this.itineraryItemRepository = itineraryItemRepository;
        this.chatMessageRepository = chatMessageRepository;
    }

    @Transactional
    public TripDetailResponse generateItinerary(String userEmail, GenerateItineraryRequest request) {
        UserEntity user = authService.getByEmail(userEmail);
        String prefs = (request.preferences() != null && !request.preferences().isBlank())
                ? request.preferences()
                : (user.getTravelPreferences() != null ? user.getTravelPreferences() : "Khám phá, Ẩm thực");

        String systemPrompt = """
                Bạn là chuyên gia lập lịch trình du lịch thông minh Đi Đâu Vi Vu.
                Chỉ trả về JSON hợp lệ đúng cấu trúc:
                {"title":string,"destinationLat":number,"destinationLon":number,"items":[{"dayNumber":int,"timeSlot":"MORNING|NOON|AFTERNOON|EVENING","placeName":string,"description":string,"address":string,"latitude":number,"longitude":number,"estimatedCost":number}]}
                dayNumber từ 1 đến số ngày yêu cầu. timeSlot chỉ dùng MORNING, NOON, AFTERNOON, EVENING.
                estimatedCost tính bằng VND (>= 0). Tọa độ latitude/longitude phải chính xác theo địa điểm thực tế.
                """;

        String userPrompt = String.format(
                "Tạo lịch trình du lịch %s trong %d ngày, ngân sách dự kiến %s VND, sở thích: %s.",
                request.destination(), request.days(), request.budget().toPlainString(), prefs
        );

        String rawJson = geminiClient.generateStructuredJson(systemPrompt, userPrompt, buildItinerarySchema());
        AiItineraryPayload payload = parseAndValidatePayload(rawJson, request.days());

        LocalDate start = request.startDate() != null ? request.startDate() : LocalDate.now().plusDays(1);
        LocalDate end = start.plusDays(request.days() - 1L);

        TripEntity trip = new TripEntity();
        trip.setTitle(payload.title().trim());
        trip.setDestination(request.destination().trim());
        trip.setLatitude(payload.destinationLat());
        trip.setLongitude(payload.destinationLon());
        trip.setStartDate(start);
        trip.setEndDate(end);
        trip.setTotalBudget(request.budget());
        trip.setInviteCode(generateUniqueInviteCode());
        trip.setOwnerId(user.getId());
        TripEntity savedTrip = tripRepository.save(trip);

        TripMemberEntity ownerMember = new TripMemberEntity();
        ownerMember.setTripId(savedTrip.getId());
        ownerMember.setUserId(user.getId());
        ownerMember.setRole("OWNER");
        tripMemberRepository.save(ownerMember);

        List<ItineraryItemEntity> entities = new ArrayList<>();
        int order = 1;
        for (AiItineraryPayload.AiItineraryItem item : payload.items()) {
            ItineraryItemEntity entity = new ItineraryItemEntity();
            entity.setTripId(savedTrip.getId());
            entity.setDayNumber(Math.min(item.dayNumber(), request.days()));
            entity.setTimeSlot(normalizeSlot(item.timeSlot()));
            entity.setPlaceName(item.placeName().trim());
            entity.setDescription(item.description());
            entity.setAddress(item.address());
            entity.setLatitude(item.latitude());
            entity.setLongitude(item.longitude());
            entity.setEstimatedCost(item.estimatedCost() != null ? item.estimatedCost() : BigDecimal.ZERO);
            entity.setSortOrder(order++);
            entities.add(entity);
        }
        List<ItineraryItemResponse> savedItems = itineraryItemRepository.saveAll(entities).stream()
                .map(ItineraryItemResponse::from)
                .toList();

        return TripDetailResponse.of(savedTrip, "OWNER", savedItems);
    }

    @Transactional
    public ChatMessageResponse chat(String userEmail, ChatRequest request) {
        UserEntity user = authService.getByEmail(userEmail);
        String tripContext = "";

        if (request.tripId() != null) {
            if (!tripMemberRepository.existsByTripIdAndUserId(request.tripId(), user.getId())) {
                throw new AccessDeniedException("Not a member of this trip");
            }
            TripEntity trip = tripRepository.findById(request.tripId())
                    .orElseThrow(() -> new EntityNotFoundException("Trip not found"));
            tripContext = String.format("Ngữ cảnh chuyến đi: %s (%s -> %s, ngân sách %s VND). ",
                    trip.getDestination(), trip.getStartDate(), trip.getEndDate(), trip.getTotalBudget());
        }

        ChatMessageEntity userMsg = new ChatMessageEntity();
        userMsg.setTripId(request.tripId());
        userMsg.setUserId(user.getId());
        userMsg.setSenderRole("USER");
        userMsg.setContent(request.message().trim());
        chatMessageRepository.save(userMsg);

        String systemPrompt = "Bạn là trợ lý du lịch thông minh Đi Đâu Vi Vu. Trả lời ngắn gọn, thực tế, bằng tiếng Việt. "
                + tripContext;
        String reply = geminiClient.generateText(systemPrompt, request.message().trim());

        ChatMessageEntity assistantMsg = new ChatMessageEntity();
        assistantMsg.setTripId(request.tripId());
        assistantMsg.setUserId(user.getId());
        assistantMsg.setSenderRole("ASSISTANT");
        assistantMsg.setContent(reply);
        return ChatMessageResponse.from(chatMessageRepository.save(assistantMsg));
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getChatHistory(String userEmail, Long tripId) {
        UserEntity user = authService.getByEmail(userEmail);
        if (tripId != null) {
            if (!tripMemberRepository.existsByTripIdAndUserId(tripId, user.getId())) {
                throw new AccessDeniedException("Not a member of this trip");
            }
            return chatMessageRepository.findByUserIdAndTripIdOrderByCreatedAtAsc(user.getId(), tripId).stream()
                    .map(ChatMessageResponse::from)
                    .toList();
        }
        return chatMessageRepository.findByUserIdAndTripIdIsNullOrderByCreatedAtAsc(user.getId()).stream()
                .map(ChatMessageResponse::from)
                .toList();
    }

    private AiItineraryPayload parseAndValidatePayload(String rawJson, int maxDays) {
        try {
            AiItineraryPayload payload = objectMapper.readValue(rawJson, AiItineraryPayload.class);
            Set<ConstraintViolation<AiItineraryPayload>> violations = validator.validate(payload);
            if (!violations.isEmpty()) {
                String msg = violations.stream()
                        .map(v -> v.getPropertyPath() + " " + v.getMessage())
                        .collect(Collectors.joining(", "));
                throw new IllegalStateException("AI returned invalid itinerary schema: " + msg);
            }
            for (AiItineraryPayload.AiItineraryItem item : payload.items()) {
                if (item.dayNumber() > maxDays) {
                    throw new IllegalStateException("AI returned dayNumber exceeding requested days");
                }
            }
            return payload;
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to parse AI itinerary JSON", ex);
        }
    }

    private String normalizeSlot(String slot) {
        String upper = slot.trim().toUpperCase();
        return VALID_SLOTS.contains(upper) ? upper : "MORNING";
    }

    private String generateUniqueInviteCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("VV");
            for (int i = 0; i < 6; i++) {
                sb.append(INVITE_CHARS.charAt(RANDOM.nextInt(INVITE_CHARS.length())));
            }
            String code = sb.toString();
            if (!tripRepository.existsByInviteCode(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Could not generate unique invite code");
    }

    private Map<String, Object> buildItinerarySchema() {
        return Map.of(
                "type", "OBJECT",
                "required", List.of("title", "items"),
                "properties", Map.of(
                        "title", Map.of("type", "STRING"),
                        "destinationLat", Map.of("type", "NUMBER"),
                        "destinationLon", Map.of("type", "NUMBER"),
                        "items", Map.of(
                                "type", "ARRAY",
                                "items", Map.of(
                                        "type", "OBJECT",
                                        "required", List.of("dayNumber", "timeSlot", "placeName"),
                                        "properties", Map.of(
                                                "dayNumber", Map.of("type", "INTEGER"),
                                                "timeSlot", Map.of("type", "STRING"),
                                                "placeName", Map.of("type", "STRING"),
                                                "description", Map.of("type", "STRING"),
                                                "address", Map.of("type", "STRING"),
                                                "latitude", Map.of("type", "NUMBER"),
                                                "longitude", Map.of("type", "NUMBER"),
                                                "estimatedCost", Map.of("type", "NUMBER")
                                        )
                                )
                        )
                )
        );
    }
}
