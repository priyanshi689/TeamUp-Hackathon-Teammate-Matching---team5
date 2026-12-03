package com.teamup.service;

import com.teamup.dto.TeamUpDtos.*;
import com.teamup.model.Match;
import com.teamup.model.Profile;
import com.teamup.model.Swipe;
import com.teamup.repository.BlockRepository;
import com.teamup.repository.MatchRepository;
import com.teamup.repository.ProfileRepository;
import com.teamup.repository.SwipeRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class MatchingService {

    private final ProfileRepository profileRepository;
    private final SwipeRepository swipeRepository;
    private final MatchRepository matchRepository;
    private final BlockRepository blockRepository;

    public MatchingService(ProfileRepository profileRepository,
                           SwipeRepository swipeRepository,
                           MatchRepository matchRepository,
                           BlockRepository blockRepository) {
        this.profileRepository = profileRepository;
        this.swipeRepository = swipeRepository;
        this.matchRepository = matchRepository;
        this.blockRepository = blockRepository;
    }

    @Transactional(readOnly = true)
    public List<CandidateDto> getRankedCandidates(Long eventId, Long currentUserId) {
        Profile myProfile = profileRepository.findByUserIdAndEventId(currentUserId, eventId).orElse(null);

        Set<Long> swipedUserIds = swipeRepository.findByEventIdAndSwiperId(eventId, currentUserId)
                .stream()
                .map(Swipe::getTargetId)
                .collect(Collectors.toSet());

        Set<Long> blockedUserIds = new HashSet<>(blockRepository.findAllBlockedPeerIds(currentUserId));

        List<Profile> allProfiles = profileRepository.findByEventId(eventId);

        List<CandidateDto> ranked = new ArrayList<>();
        for (Profile candidate : allProfiles) {
            Long cid = candidate.getUserId();
            if (cid.equals(currentUserId)) continue;
            if (swipedUserIds.contains(cid)) continue;
            if (blockedUserIds.contains(cid)) continue;

            ranked.add(scoreCandidate(myProfile, candidate));
        }

        ranked.sort(Comparator.comparingInt(CandidateDto::compatibilityScore).reversed()
                .thenComparing(CandidateDto::displayName));
        return ranked;
    }

    private CandidateDto scoreCandidate(Profile me, Profile them) {
        List<String> theirSkills = parseTags(them.getSkills());
        List<String> theirDesired = parseTags(them.getDesiredSkills());
        List<String> theirSlots = parseTags(them.getAvailabilitySlots());

        if (me == null) {
            return new CandidateDto(
                    them.getUserId(), them.getEventId(), them.getDisplayName(),
                    them.getHeadline(), them.getBio(), theirSkills, theirDesired,
                    them.getPrimaryRole(), them.getAvailabilityHours(), theirSlots,
                    them.getTimezone(), them.getGithubUrl(), them.getAvatarColor(),
                    65,
                    "Create your event profile to unlock personalized skill & availability explanations.",
                    List.of(), List.of(), theirSlots
            );
        }

        List<String> mySkills = parseTags(me.getSkills());
        List<String> myDesired = parseTags(me.getDesiredSkills());
        List<String> mySlots = parseTags(me.getAvailabilitySlots());

        List<String> theyBring = intersectIgnoreCase(myDesired, theirSkills);
        List<String> youBring = intersectIgnoreCase(theirDesired, mySkills);
        List<String> sharedSlots = intersectIgnoreCase(mySlots, theirSlots);

        int skillScore = Math.min(45, (theyBring.size() * 15) + (youBring.size() * 10));
        boolean complementaryRole = !me.getPrimaryRole().equalsIgnoreCase(them.getPrimaryRole());
        int roleScore = complementaryRole ? 20 : 8;

        int slotScore = Math.min(25, sharedSlots.size() * 8);
        int hourDiff = Math.abs(me.getAvailabilityHours() - them.getAvailabilityHours());
        int hourScore = Math.max(0, 10 - (hourDiff / 3));

        int totalScore = Math.max(15, Math.min(99, skillScore + roleScore + slotScore + hourScore));

        List<String> reasons = new ArrayList<>();
        if (!theyBring.isEmpty()) {
            reasons.add("Brings " + String.join(", ", theyBring) + " you're looking for");
        }
        if (!youBring.isEmpty()) {
            reasons.add("needs your " + String.join(", ", youBring));
        }
        if (complementaryRole) {
            reasons.add("complementary " + them.getPrimaryRole() + " role");
        }
        if (!sharedSlots.isEmpty()) {
            reasons.add(sharedSlots.size() + " overlapping availability slot" + (sharedSlots.size() > 1 ? "s" : ""));
        }
        String explanation = reasons.isEmpty()
                ? "Active participant in this hackathon (" + them.getAvailabilityHours() + "h available)."
                : String.join(" • ", reasons);

        return new CandidateDto(
                them.getUserId(), them.getEventId(), them.getDisplayName(),
                them.getHeadline(), them.getBio(), theirSkills, theirDesired,
                them.getPrimaryRole(), them.getAvailabilityHours(), theirSlots,
                them.getTimezone(), them.getGithubUrl(), them.getAvatarColor(),
                totalScore, explanation, theyBring, youBring, sharedSlots
        );
    }

    @Transactional
    public SwipeResponse recordSwipe(Long swiperId, SwipeRequest req) {
        if (swiperId.equals(req.targetUserId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot swipe on yourself");
        }
        if (blockRepository.isBlockedEitherWay(swiperId, req.targetUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot interact with a blocked user");
        }

        Swipe swipe = swipeRepository.findByEventIdAndSwiperIdAndTargetId(req.eventId(), swiperId, req.targetUserId())
                .orElseGet(() -> new Swipe(req.eventId(), swiperId, req.targetUserId(), req.direction()));
        swipe.setDirection(req.direction());
        swipe = swipeRepository.save(swipe);

        if (req.direction() == Swipe.Direction.LIKE) {
            boolean mutualLike = swipeRepository.existsByEventIdAndSwiperIdAndTargetIdAndDirection(
                    req.eventId(), req.targetUserId(), swiperId, Swipe.Direction.LIKE);

            if (mutualLike) {
                Match match = findOrCreateCanonicalMatch(req.eventId(), swiperId, req.targetUserId());
                return new SwipeResponse(swipe.getId(), swipe.getDirection(), true, match.getId());
            }
        }

        return new SwipeResponse(swipe.getId(), swipe.getDirection(), false, null);
    }

    private Match findOrCreateCanonicalMatch(Long eventId, Long user1, Long user2) {
        long userA = Math.min(user1, user2);
        long userB = Math.max(user1, user2);

        return matchRepository.findByEventIdAndUserAIdAndUserBId(eventId, userA, userB)
                .orElseGet(() -> {
                    try {
                        return matchRepository.saveAndFlush(Match.createCanonical(eventId, userA, userB));
                    } catch (DataIntegrityViolationException ex) {
                        return matchRepository.findByEventIdAndUserAIdAndUserBId(eventId, userA, userB)
                                .orElseThrow(() -> ex);
                    }
                });
    }

    @Transactional(readOnly = true)
    public List<MatchDto> getMatchesForUser(Long userId, Long eventId) {
        List<Match> matches = (eventId != null)
                ? matchRepository.findAllForUserInEvent(eventId, userId)
                : matchRepository.findAllForUser(userId);

        List<MatchDto> result = new ArrayList<>();
        for (Match m : matches) {
            Long peerId = m.otherUser(userId);
            if (blockRepository.isBlockedEitherWay(userId, peerId)) continue;

            Profile peerProfile = profileRepository.findByUserIdAndEventId(peerId, m.getEventId()).orElse(null);
            result.add(new MatchDto(
                    m.getId(),
                    m.getEventId(),
                    peerId,
                    peerProfile != null ? peerProfile.getDisplayName() : "User #" + peerId,
                    peerProfile != null ? peerProfile.getHeadline() : "",
                    peerProfile != null ? peerProfile.getPrimaryRole() : "Participant",
                    peerProfile != null ? peerProfile.getAvatarColor() : "#6366f1",
                    peerProfile != null ? parseTags(peerProfile.getSkills()) : List.of(),
                    m.getCreatedAt()
            ));
        }
        return result;
    }

    public static List<String> parseTags(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    private List<String> intersectIgnoreCase(List<String> a, List<String> b) {
        Set<String> bLower = b.stream().map(String::toLowerCase).collect(Collectors.toSet());
        return a.stream()
                .filter(item -> bLower.contains(item.toLowerCase()))
                .toList();
    }
}
