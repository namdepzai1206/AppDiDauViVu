package com.didauvivu.repository;

import com.didauvivu.entity.TripMemberEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TripMemberRepository extends JpaRepository<TripMemberEntity, Long> {
    boolean existsByTripIdAndUserId(Long tripId, Long userId);
    Optional<TripMemberEntity> findByTripIdAndUserId(Long tripId, Long userId);
}
