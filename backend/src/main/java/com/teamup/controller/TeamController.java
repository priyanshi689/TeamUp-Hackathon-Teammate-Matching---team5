package com.teamup.controller;

import com.teamup.auth.UserPrincipal;
import com.teamup.dto.TeamUpDtos.*;
import com.teamup.service.TeamService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @GetMapping("/events/{eventId}/teams")
    public List<TeamDto> getTeamsByEvent(@PathVariable Long eventId) {
        return teamService.getTeamsForEvent(eventId);
    }

    @GetMapping("/teams/{id}")
    public TeamDto getTeam(@PathVariable Long id) {
        return teamService.getTeam(id);
    }

    @PostMapping("/teams")
    public ResponseEntity<TeamDto> createTeam(@Valid @RequestBody CreateTeamRequest req,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(teamService.createTeam(principal.getId(), req));
    }

    @PostMapping("/teams/{id}/invitations")
    public ResponseEntity<InvitationDto> sendInvitation(@PathVariable Long id,
                                                        @Valid @RequestBody SendInvitationRequest req,
                                                        @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(teamService.sendInvitation(id, principal.getId(), req));
    }

    @GetMapping("/invitations/me")
    public List<InvitationDto> getMyInvitations(@AuthenticationPrincipal UserPrincipal principal) {
        return teamService.getMyInvitations(principal.getId());
    }

    @PostMapping("/invitations/{id}/accept")
    public InvitationDto acceptInvitation(@PathVariable Long id,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        return teamService.acceptInvitation(id, principal.getId());
    }

    @PostMapping("/invitations/{id}/decline")
    public InvitationDto declineInvitation(@PathVariable Long id,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return teamService.declineInvitation(id, principal.getId());
    }

    @PostMapping("/teams/{id}/transfer-captain")
    public TeamDto transferCaptain(@PathVariable Long id,
                                   @Valid @RequestBody TransferCaptainRequest req,
                                   @AuthenticationPrincipal UserPrincipal principal) {
        return teamService.transferCaptain(id, principal.getId(), req.newCaptainUserId());
    }

    @GetMapping("/teams/{id}/invitations")
    public List<InvitationDto> getTeamInvitations(@PathVariable Long id,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        return teamService.getTeamInvitations(id, principal.getId());
    }

    @PostMapping("/invitations/{id}/cancel")
    public InvitationDto cancelInvitation(@PathVariable Long id,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        return teamService.cancelInvitation(id, principal.getId());
    }

    @PostMapping("/teams/{id}/leave")
    public ResponseEntity<Void> leaveTeam(@PathVariable Long id,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        teamService.leaveTeam(id, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
