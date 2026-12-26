package com.didauvivu.security;

import com.didauvivu.repository.TripMemberRepository;
import org.springframework.lang.NonNull;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Authenticates STOMP CONNECT frames via JWT and enforces trip_members membership on SUBSCRIBE.
 */
@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final Pattern TRIP_TOPIC_PATTERN = Pattern.compile("^/topic/trips/(\\d+)$");

    private final JwtService jwtService;
    private final TripMemberRepository tripMemberRepository;

    public StompAuthChannelInterceptor(JwtService jwtService, TripMemberRepository tripMemberRepository) {
        this.jwtService = jwtService;
        this.tripMemberRepository = tripMemberRepository;
    }

    @Override
    public Message<?> preSend(@NonNull Message<?> message, @NonNull MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) return message;

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String authHeader = accessor.getFirstNativeHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                throw new AccessDeniedException("Missing STOMP Authorization header");
            }
            String token = authHeader.substring(7);
            if (!jwtService.isValid(token)) {
                throw new AccessDeniedException("Invalid STOMP JWT token");
            }
            Long userId = jwtService.extractUserId(token);
            String email = jwtService.extractEmail(token);
            accessor.setUser(new StompPrincipal(userId, email));
        } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            Principal user = accessor.getUser();
            if (!(user instanceof StompPrincipal principal)) {
                throw new AccessDeniedException("Unauthenticated STOMP session");
            }
            String dest = accessor.getDestination();
            if (dest != null) {
                Matcher matcher = TRIP_TOPIC_PATTERN.matcher(dest);
                if (matcher.matches()) {
                    Long tripId = Long.parseLong(matcher.group(1));
                    if (!tripMemberRepository.existsByTripIdAndUserId(tripId, principal.userId())) {
                        throw new AccessDeniedException("Not a member of trip " + tripId);
                    }
                }
            }
        }
        return message;
    }

    public record StompPrincipal(Long userId, String email) implements Principal {
        @Override
        public String getName() {
            return email;
        }
    }
}
