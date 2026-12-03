package com.teamup.repository;

import com.teamup.model.Invitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {
    List<Invitation> findByInviteeIdOrderByCreatedAtDesc(Long inviteeId);
    List<Invitation> findByTeamIdOrderByCreatedAtDesc(Long teamId);
    boolean existsByTeamIdAndInviteeIdAndStatus(Long teamId, Long inviteeId, Invitation.Status status);
    List<Invitation> findByInviteeIdAndStatus(Long inviteeId, Invitation.Status status);
}
