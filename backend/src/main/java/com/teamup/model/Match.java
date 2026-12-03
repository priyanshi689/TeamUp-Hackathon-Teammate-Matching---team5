package com.teamup.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "matches", uniqueConstraints = {
        @UniqueConstraint(name = "uq_match_event_pair", columnNames = {"event_id", "user_a_id", "user_b_id"})
})
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "user_a_id", nullable = false)
    private Long userAId;

    @Column(name = "user_b_id", nullable = false)
    private Long userBId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Match() {}

    public static Match createCanonical(Long eventId, Long user1, Long user2) {
        Match m = new Match();
        m.eventId = eventId;
        if (user1 < user2) {
            m.userAId = user1;
            m.userBId = user2;
        } else {
            m.userAId = user2;
            m.userBId = user1;
        }
        return m;
    }

    public boolean involves(Long userId) {
        return userAId.equals(userId) || userBId.equals(userId);
    }

    public Long otherUser(Long userId) {
        return userAId.equals(userId) ? userBId : userAId;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }

    public Long getUserAId() { return userAId; }
    public void setUserAId(Long userAId) { this.userAId = userAId; }

    public Long getUserBId() { return userBId; }
    public void setUserBId(Long userBId) { this.userBId = userBId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
