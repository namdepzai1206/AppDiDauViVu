package com.didauvivu.repository;

import com.didauvivu.entity.ChatMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, Long> {
    List<ChatMessageEntity> findByUserIdAndTripIdOrderByCreatedAtAsc(Long userId, Long tripId);
    List<ChatMessageEntity> findByUserIdAndTripIdIsNullOrderByCreatedAtAsc(Long userId);
}
