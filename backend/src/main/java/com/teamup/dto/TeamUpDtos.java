package com.teamup.dto;

import com.teamup.model.Invitation;
import com.teamup.model.Report;
import com.teamup.model.Swipe;
import com.teamup.model.TeamMember;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class TeamUpDtos {

    public record EventRequest(
            @NotBlank @Size(max = 150) String title,
            String description,
            @Size(max = 100) String theme,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            @Min(2) @Max(10) int maxTeamSize
    ) {}

    public record ProfileRequest(
            @NotBlank @Size(max = 120) String displayName,
            @Size(max = 200) String headline,
            String bio,
            @NotBlank String skills,
            String desiredSkills,
            @NotBlank String primaryRole,
            @Min(1) @Max(72) int availabilityHours,
            @NotBlank String availabilitySlots,
            String timezone,
            String githubUrl,
            String avatarColor
    ) {}

    public record CandidateDto(
            Long userId,
            Long eventId,
            String displayName,
            String headline,
            String bio,
            List<String> skills,
            List<String> desiredSkills,
            String primaryRole,
            int availabilityHours,
            List<String> availabilitySlots,
            String timezone,
            String githubUrl,
            String avatarColor,
            int compatibilityScore,
            String explanation,
            List<String> complementarySkillsTheyBring,
            List<String> complementarySkillsYouBring,
            List<String> sharedAvailabilitySlots
    ) {}

    public record SwipeRequest(
            @NotNull Long eventId,
            @NotNull Long targetUserId,
            @NotNull Swipe.Direction direction
    ) {}

    public record SwipeResponse(
            Long swipeId,
            Swipe.Direction direction,
            boolean matched,
            Long matchId
    ) {}

    public record MatchDto(
            Long matchId,
            Long eventId,
            Long peerUserId,
            String peerDisplayName,
            String peerHeadline,
            String peerPrimaryRole,
            String peerAvatarColor,
            List<String> peerSkills,
            LocalDateTime createdAt
    ) {}

    public record ChatMessageRequest(
            @NotBlank @Size(max = 2000) String content
    ) {}

    public record ChatMessageDto(
            Long id,
            Long matchId,
            Long senderId,
            String senderName,
            String content,
            LocalDateTime sentAt
    ) {}

    public record CreateTeamRequest(
            @NotNull Long eventId,
            @NotBlank @Size(max = 120) String name,
            String description,
            @Min(2) @Max(10) Integer maxSize
    ) {}

    public record TeamMemberDto(
            Long userId,
            String fullName,
            String primaryRole,
            TeamMember.TeamRole roleInTeam,
            LocalDateTime joinedAt
    ) {}

    public record TeamDto(
            Long id,
            Long eventId,
            String name,
            String description,
            Long captainId,
            int maxSize,
            int currentSize,
            List<TeamMemberDto> members
    ) {}

    public record SendInvitationRequest(
            @NotNull Long inviteeId,
            @Size(max = 300) String message
    ) {}

    public record InvitationDto(
            Long id,
            Long teamId,
            String teamName,
            Long eventId,
            Long inviterId,
            String inviterName,
            Long inviteeId,
            String inviteeName,
            Invitation.Status status,
            String message,
            LocalDateTime createdAt
    ) {}

    public record TransferCaptainRequest(
            @NotNull Long newCaptainUserId
    ) {}

    public record BlockRequest(
            @NotNull Long targetUserId
    ) {}

    public record ReportRequest(
            @NotNull Long reportedUserId,
            Long eventId,
            @NotBlank @Size(max = 120) String reason,
            String details
    ) {}

    public record UpdateReportStatusRequest(
            @NotNull Report.Status status
    ) {}

    public record BlockedUserDto(
            Long userId,
            String fullName,
            String email,
            LocalDateTime blockedAt
    ) {}

    public record AdminReportDto(
            Long id,
            Long reporterId,
            String reporterName,
            Long reportedId,
            String reportedName,
            boolean reportedEnabled,
            Long eventId,
            String reason,
            String details,
            Report.Status status,
            LocalDateTime createdAt
    ) {}

    public record UserStatusRequest(
            @NotNull Boolean enabled
    ) {}
}
