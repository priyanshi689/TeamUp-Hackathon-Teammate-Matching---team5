package com.teamup.repository;

import com.teamup.model.Swipe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SwipeRepository extends JpaRepository<Swipe, Long> {
    Optional<Swipe> findByEventIdAndSwiperIdAndTargetId(Long eventId, Long swiperId, Long targetId);
    List<Swipe> findByEventIdAndSwiperId(Long eventId, Long swiperId);
    boolean existsByEventIdAndSwiperIdAndTargetIdAndDirection(
            Long eventId, Long swiperId, Long targetId, Swipe.Direction direction);
}
