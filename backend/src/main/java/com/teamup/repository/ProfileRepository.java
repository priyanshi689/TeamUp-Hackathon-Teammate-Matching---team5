package com.teamup.repository;

import com.teamup.model.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProfileRepository extends JpaRepository<Profile, Long> {
    Optional<Profile> findByUserIdAndEventId(Long userId, Long eventId);
    List<Profile> findByEventId(Long eventId);
}
