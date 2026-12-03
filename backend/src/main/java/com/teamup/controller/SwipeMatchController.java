package com.teamup.controller;

import com.teamup.auth.UserPrincipal;
import com.teamup.dto.TeamUpDtos.MatchDto;
import com.teamup.dto.TeamUpDtos.SwipeRequest;
import com.teamup.dto.TeamUpDtos.SwipeResponse;
import com.teamup.service.MatchingService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SwipeMatchController {

    private final MatchingService matchingService;

    public SwipeMatchController(MatchingService matchingService) {
        this.matchingService = matchingService;
    }

    @PostMapping("/swipes")
    public SwipeResponse swipe(@Valid @RequestBody SwipeRequest req,
                               @AuthenticationPrincipal UserPrincipal principal) {
        return matchingService.recordSwipe(principal.getId(), req);
    }

    @GetMapping("/matches")
    public List<MatchDto> getMatches(@RequestParam(required = false) Long eventId,
                                     @AuthenticationPrincipal UserPrincipal principal) {
        return matchingService.getMatchesForUser(principal.getId(), eventId);
    }
}
