package com.teamup.service;

import com.teamup.auth.Role;
import com.teamup.auth.User;
import com.teamup.auth.UserRepository;
import com.teamup.dto.TeamUpDtos.*;
import com.teamup.model.*;
import com.teamup.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final InvitationRepository invitationRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final BlockRepository blockRepository;

    public TeamService(TeamRepository teamRepository,
                       TeamMemberRepository teamMemberRepository,
                       InvitationRepository invitationRepository,
                       EventRepository eventRepository,
                       UserRepository userRepository,
                       ProfileRepository profileRepository,
                       BlockRepository blockRepository) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.invitationRepository = invitationRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.blockRepository = blockRepository;
    }

    @Transactional
    public TeamDto createTeam(Long creatorId, CreateTeamRequest req) {
        Event event = eventRepository.findById(req.eventId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));

        if (teamMemberRepository.existsByEventIdAndUserId(req.eventId(), creatorId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You are already in a team for this event");
        }

        int maxSize = (req.maxSize() != null) ? Math.min(req.maxSize(), event.getMaxTeamSize()) : event.getMaxTeamSize();

        Team team = new Team();
        team.setEventId(req.eventId());
        team.setName(req.name().trim());
        team.setDescription(req.description());
        team.setCaptainId(creatorId);
        team.setMaxSize(maxSize);
        team = teamRepository.save(team);

        teamMemberRepository.save(new TeamMember(team.getId(), creatorId, req.eventId(), TeamMember.TeamRole.CAPTAIN));

        User creator = userRepository.findById(creatorId).orElse(null);
        if (creator != null && creator.getRole() == Role.PARTICIPANT) {
            creator.setRole(Role.CAPTAIN);
            userRepository.save(creator);
        }

        return toTeamDto(team);
    }

    @Transactional(readOnly = true)
    public List<TeamDto> getTeamsForEvent(Long eventId) {
        return teamRepository.findByEventId(eventId).stream()
                .map(this::toTeamDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public TeamDto getTeam(Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        return toTeamDto(team);
    }

    @Transactional
    public InvitationDto sendInvitation(Long teamId, Long inviterId, SendInvitationRequest req) {
        Team team = teamRepository.findByIdForUpdate(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        if (!team.getCaptainId().equals(inviterId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the team captain can send invitations");
        }
        if (inviterId.equals(req.inviteeId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot invite yourself");
        }
        if (blockRepository.isBlockedEitherWay(inviterId, req.inviteeId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot invite a blocked user");
        }

        long currentCount = teamMemberRepository.countByTeamId(team.getId());
        if (currentCount >= team.getMaxSize()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Team is already full");
        }

        if (teamMemberRepository.existsByEventIdAndUserId(team.getEventId(), req.inviteeId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invitee is already in a team for this event");
        }

        if (invitationRepository.existsByTeamIdAndInviteeIdAndStatus(teamId, req.inviteeId(), Invitation.Status.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A pending invitation already exists for this user");
        }

        Invitation inv = new Invitation();
        inv.setTeamId(teamId);
        inv.setInviterId(inviterId);
        inv.setInviteeId(req.inviteeId());
        inv.setMessage(req.message());
        inv.setStatus(Invitation.Status.PENDING);
        inv = invitationRepository.save(inv);

        return toInvitationDto(inv, team);
    }

    /**
     * Atomic team-size enforcement:
     * Acquires a PESSIMISTIC_WRITE lock on the Team row so concurrent accepts
     * serialize and can NEVER overfill team.maxSize.
     */
    @Transactional
    public InvitationDto acceptInvitation(Long invitationId, Long userId) {
        Invitation inv = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));

        if (!inv.getInviteeId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This invitation is not addressed to you");
        }
        if (inv.getStatus() != Invitation.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invitation is no longer pending");
        }

        Team team = teamRepository.findByIdForUpdate(inv.getTeamId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        long currentCount = teamMemberRepository.countByTeamId(team.getId());
        if (currentCount >= team.getMaxSize()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Team '" + team.getName() + "' is already at max capacity (" + team.getMaxSize() + ")");
        }

        if (teamMemberRepository.existsByEventIdAndUserId(team.getEventId(), userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already belong to a team in this event");
        }

        teamMemberRepository.save(new TeamMember(team.getId(), userId, team.getEventId(), TeamMember.TeamRole.MEMBER));
        inv.setStatus(Invitation.Status.ACCEPTED);
        inv.setRespondedAt(LocalDateTime.now());
        inv = invitationRepository.save(inv);

        // Cancel/decline other pending invitations for this user in the same event
        List<Invitation> otherPending = invitationRepository.findByInviteeIdAndStatus(userId, Invitation.Status.PENDING);
        for (Invitation other : otherPending) {
            Team otherTeam = teamRepository.findById(other.getTeamId()).orElse(null);
            if (otherTeam != null && otherTeam.getEventId().equals(team.getEventId())) {
                other.setStatus(Invitation.Status.CANCELLED);
                other.setRespondedAt(LocalDateTime.now());
                invitationRepository.save(other);
            }
        }

        return toInvitationDto(inv, team);
    }

    @Transactional
    public InvitationDto declineInvitation(Long invitationId, Long userId) {
        Invitation inv = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));

        if (!inv.getInviteeId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This invitation is not addressed to you");
        }
        if (inv.getStatus() != Invitation.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invitation is no longer pending");
        }

        inv.setStatus(Invitation.Status.DECLINED);
        inv.setRespondedAt(LocalDateTime.now());
        inv = invitationRepository.save(inv);

        Team team = teamRepository.findById(inv.getTeamId()).orElse(null);
        return toInvitationDto(inv, team);
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> getMyInvitations(Long userId) {
        return invitationRepository.findByInviteeIdOrderByCreatedAtDesc(userId).stream()
                .map(inv -> toInvitationDto(inv, teamRepository.findById(inv.getTeamId()).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> getTeamInvitations(Long teamId, Long requesterId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        if (!team.getCaptainId().equals(requesterId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the team captain can view team invitations");
        }
        return invitationRepository.findByTeamIdOrderByCreatedAtDesc(teamId).stream()
                .map(inv -> toInvitationDto(inv, team))
                .toList();
    }

    @Transactional
    public InvitationDto cancelInvitation(Long invitationId, Long captainId) {
        Invitation inv = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));
        Team team = teamRepository.findById(inv.getTeamId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        if (!team.getCaptainId().equals(captainId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the team captain can cancel invitations");
        }
        if (inv.getStatus() != Invitation.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending invitations can be cancelled");
        }

        inv.setStatus(Invitation.Status.CANCELLED);
        inv.setRespondedAt(LocalDateTime.now());
        inv = invitationRepository.save(inv);
        return toInvitationDto(inv, team);
    }

    @Transactional
    public void leaveTeam(Long teamId, Long userId) {
        Team team = teamRepository.findByIdForUpdate(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        TeamMember member = teamMemberRepository.findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "You are not a member of this team"));

        long memberCount = teamMemberRepository.countByTeamId(teamId);
        if (team.getCaptainId().equals(userId)) {
            if (memberCount > 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Transfer captaincy to another member before leaving the team");
            }
            teamMemberRepository.delete(member);
            teamRepository.delete(team);
            return;
        }

        teamMemberRepository.delete(member);
    }

    @Transactional
    public TeamDto transferCaptain(Long teamId, Long currentCaptainId, Long newCaptainUserId) {
        Team team = teamRepository.findByIdForUpdate(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        if (!team.getCaptainId().equals(currentCaptainId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the current captain can transfer captaincy");
        }
        if (currentCaptainId.equals(newCaptainUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You are already the captain");
        }

        TeamMember oldCaptainMember = teamMemberRepository.findByTeamIdAndUserId(teamId, currentCaptainId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Current captain membership not found"));
        TeamMember newCaptainMember = teamMemberRepository.findByTeamIdAndUserId(teamId, newCaptainUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target user is not a member of this team"));

        oldCaptainMember.setRoleInTeam(TeamMember.TeamRole.MEMBER);
        newCaptainMember.setRoleInTeam(TeamMember.TeamRole.CAPTAIN);
        teamMemberRepository.save(oldCaptainMember);
        teamMemberRepository.save(newCaptainMember);

        team.setCaptainId(newCaptainUserId);
        team = teamRepository.save(team);

        User newCap = userRepository.findById(newCaptainUserId).orElse(null);
        if (newCap != null && newCap.getRole() == Role.PARTICIPANT) {
            newCap.setRole(Role.CAPTAIN);
            userRepository.save(newCap);
        }

        return toTeamDto(team);
    }

    private TeamDto toTeamDto(Team team) {
        List<TeamMember> members = teamMemberRepository.findByTeamId(team.getId());
        List<Long> userIds = members.stream().map(TeamMember::getUserId).toList();
        Map<Long, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        List<TeamMemberDto> memberDtos = members.stream().map(m -> {
            User u = users.get(m.getUserId());
            Profile p = profileRepository.findByUserIdAndEventId(m.getUserId(), team.getEventId()).orElse(null);
            return new TeamMemberDto(
                    m.getUserId(),
                    u != null ? u.getFullName() : "User #" + m.getUserId(),
                    p != null ? p.getPrimaryRole() : "Participant",
                    m.getRoleInTeam(),
                    m.getJoinedAt()
            );
        }).toList();

        return new TeamDto(
                team.getId(),
                team.getEventId(),
                team.getName(),
                team.getDescription(),
                team.getCaptainId(),
                team.getMaxSize(),
                memberDtos.size(),
                memberDtos
        );
    }

    private InvitationDto toInvitationDto(Invitation inv, Team team) {
        String inviterName = userRepository.findById(inv.getInviterId()).map(User::getFullName).orElse("Unknown");
        String inviteeName = userRepository.findById(inv.getInviteeId()).map(User::getFullName).orElse("Unknown");
        return new InvitationDto(
                inv.getId(),
                inv.getTeamId(),
                team != null ? team.getName() : "Team #" + inv.getTeamId(),
                team != null ? team.getEventId() : null,
                inv.getInviterId(),
                inviterName,
                inv.getInviteeId(),
                inviteeName,
                inv.getStatus(),
                inv.getMessage(),
                inv.getCreatedAt()
        );
    }
}
