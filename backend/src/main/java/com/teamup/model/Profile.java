package com.teamup.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "profiles", uniqueConstraints = {
        @UniqueConstraint(name = "uq_profile_user_event", columnNames = {"user_id", "event_id"})
})
public class Profile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(length = 200)
    private String headline;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String skills = "";

    @Column(name = "desired_skills", nullable = false, columnDefinition = "TEXT")
    private String desiredSkills = "";

    @Column(name = "primary_role", nullable = false, length = 80)
    private String primaryRole = "Full Stack";

    @Column(name = "availability_hours", nullable = false)
    private int availabilityHours = 24;

    @Column(name = "availability_slots", nullable = false, length = 255)
    private String availabilitySlots = "MORNING,AFTERNOON,EVENING";

    @Column(nullable = false, length = 60)
    private String timezone = "UTC+5:30";

    @Column(name = "github_url", length = 255)
    private String githubUrl;

    @Column(name = "avatar_color", nullable = false, length = 20)
    private String avatarColor = "#6366f1";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Profile() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public String getHeadline() { return headline; }
    public void setHeadline(String headline) { this.headline = headline; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }

    public String getSkills() { return skills; }
    public void setSkills(String skills) { this.skills = skills; }

    public String getDesiredSkills() { return desiredSkills; }
    public void setDesiredSkills(String desiredSkills) { this.desiredSkills = desiredSkills; }

    public String getPrimaryRole() { return primaryRole; }
    public void setPrimaryRole(String primaryRole) { this.primaryRole = primaryRole; }

    public int getAvailabilityHours() { return availabilityHours; }
    public void setAvailabilityHours(int availabilityHours) { this.availabilityHours = availabilityHours; }

    public String getAvailabilitySlots() { return availabilitySlots; }
    public void setAvailabilitySlots(String availabilitySlots) { this.availabilitySlots = availabilitySlots; }

    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }

    public String getGithubUrl() { return githubUrl; }
    public void setGithubUrl(String githubUrl) { this.githubUrl = githubUrl; }

    public String getAvatarColor() { return avatarColor; }
    public void setAvatarColor(String avatarColor) { this.avatarColor = avatarColor; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
