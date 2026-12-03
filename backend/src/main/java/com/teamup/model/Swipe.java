package com.teamup.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "swipes", uniqueConstraints = {
        @UniqueConstraint(name = "uq_swipe_event_pair", columnNames = {"event_id", "swiper_id", "target_id"})
})
public class Swipe {

    public enum Direction {
        LIKE, PASS
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "swiper_id", nullable = false)
    private Long swiperId;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Direction direction;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Swipe() {}

    public Swipe(Long eventId, Long swiperId, Long targetId, Direction direction) {
        this.eventId = eventId;
        this.swiperId = swiperId;
        this.targetId = targetId;
        this.direction = direction;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }

    public Long getSwiperId() { return swiperId; }
    public void setSwiperId(Long swiperId) { this.swiperId = swiperId; }

    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }

    public Direction getDirection() { return direction; }
    public void setDirection(Direction direction) { this.direction = direction; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
