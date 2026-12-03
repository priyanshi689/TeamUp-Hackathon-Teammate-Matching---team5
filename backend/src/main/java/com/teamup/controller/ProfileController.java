package com.teamup.controller;

import com.teamup.auth.UserPrincipal;
import com.teamup.dto.TeamUpDtos.CandidateDto;
import com.teamup.dto.TeamUpDtos.ProfileRequest;
import com.teamup.model.Profile;
import com.teamup.repository.EventRepository;
import com.teamup.repository.ProfileRepository;
import com.teamup.service.MatchingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/events/{eventId}")
public class ProfileController {

    private final ProfileRepository profileRepository;
    private final EventRepository eventRepository;
    private final MatchingService matchingService;

    public ProfileController(ProfileRepository profileRepository,
                             EventRepository eventRepository,
                             MatchingService matchingService) {
        this.profileRepository = profileRepository;
        this.eventRepository = eventRepository;
        this.matchingService = matchingService;
    }

    @GetMapping("/profiles/me")
    public ResponseEntity<Profile> getMyProfile(@PathVariable Long eventId,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        return profileRepository.findByUserIdAndEventId(principal.getId(), eventId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.noContent().build());
    }

    @PutMapping("/profiles/me")
    public ResponseEntity<Profile> upsertMyProfile(@PathVariable Long eventId,
                                                 @Valid @RequestBody ProfileRequest req,
                                                 @AuthenticationPrincipal UserPrincipal principal) {
        if (!eventRepository.existsById(eventId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found");
        }

        Profile profile = profileRepository.findByUserIdAndEventId(principal.getId(), eventId)
                .orElseGet(Profile::new);
        profile.setUserId(principal.getId());
        profile.setEventId(eventId);
        profile.setDisplayName(req.displayName().trim());
        profile.setHeadline(req.headline());
        profile.setBio(req.bio());
        profile.setSkills(req.skills());
        profile.setDesiredSkills(req.desiredSkills() != null ? req.desiredSkills() : "");
        profile.setPrimaryRole(req.primaryRole().trim());
        profile.setAvailabilityHours(req.availabilityHours());
        profile.setAvailabilitySlots(req.availabilitySlots());
        profile.setTimezone(req.timezone() != null && !req.timezone().isBlank() ? req.timezone() : "UTC+5:30");
        profile.setGithubUrl(req.githubUrl());
        profile.setAvatarColor(req.avatarColor() != null && !req.avatarColor().isBlank() ? req.avatarColor() : "#6366f1");

        return ResponseEntity.ok(profileRepository.save(profile));
    }

    @GetMapping("/candidates")
    public List<CandidateDto> getCandidates(@PathVariable Long eventId,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        if (!eventRepository.existsById(eventId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found");
        }
        return matchingService.getRankedCandidates(eventId, principal.getId());
    }
}
