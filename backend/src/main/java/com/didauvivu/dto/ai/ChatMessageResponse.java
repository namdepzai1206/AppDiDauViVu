package com.didauvivu.dto.ai;

import com.didauvivu.entity.ChatMessageEntity;

import java.time.Instant;

public record ChatMessageResponse(
        Long id,
        Long tripId,
        String senderRole,
        String content,
        Instant createdAt
) {
    public static ChatMessageResponse from(ChatMessageEntity e) {
        return new ChatMessageResponse(e.getId(), e.getTripId(), e.getSenderRole(), e.getContent(), e.getCreatedAt());
    }
}
