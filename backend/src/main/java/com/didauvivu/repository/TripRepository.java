package com.didauvivu.repository;

import com.didauvivu.entity.TripEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TripRepository extends JpaRepository<TripEntity, Long> {

    Optional<TripEntity> findByInviteCode(String inviteCode);

    boolean existsByInviteCode(String inviteCode);

    @Query("""
            SELECT t FROM TripEntity t
            JOIN TripMemberEntity tm ON tm.tripId = t.id
            WHERE tm.userId = :userId
            ORDER BY t.createdAt DESC
            """)
    List<TripEntity> findAllByMemberUserId(@Param("userId") Long userId);
}
