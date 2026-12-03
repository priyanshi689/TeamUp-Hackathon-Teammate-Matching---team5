package com.teamup.service;

import com.teamup.auth.User;
import com.teamup.auth.UserRepository;
import com.teamup.dto.TeamUpDtos.AdminReportDto;
import com.teamup.dto.TeamUpDtos.BlockedUserDto;
import com.teamup.dto.TeamUpDtos.ReportRequest;
import com.teamup.model.Block;
import com.teamup.model.Report;
import com.teamup.repository.BlockRepository;
import com.teamup.repository.ReportRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SafetyService {

    private final BlockRepository blockRepository;
    private final ReportRepository reportRepository;
    private final UserRepository userRepository;

    public SafetyService(BlockRepository blockRepository,
                         ReportRepository reportRepository,
                         UserRepository userRepository) {
        this.blockRepository = blockRepository;
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Block blockUser(Long blockerId, Long targetUserId) {
        if (blockerId.equals(targetUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot block yourself");
        }
        return blockRepository.findByBlockerIdAndBlockedId(blockerId, targetUserId)
                .orElseGet(() -> blockRepository.save(new Block(blockerId, targetUserId)));
    }

    @Transactional
    public void unblockUser(Long blockerId, Long targetUserId) {
        blockRepository.findByBlockerIdAndBlockedId(blockerId, targetUserId)
                .ifPresent(blockRepository::delete);
    }

    @Transactional(readOnly = true)
    public List<BlockedUserDto> getMyBlocks(Long blockerId) {
        List<Block> blocks = blockRepository.findByBlockerId(blockerId);
        List<Long> ids = blocks.stream().map(Block::getBlockedId).toList();
        Map<Long, User> users = userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        return blocks.stream().map(b -> {
            User u = users.get(b.getBlockedId());
            return new BlockedUserDto(
                    b.getBlockedId(),
                    u != null ? u.getFullName() : "User #" + b.getBlockedId(),
                    u != null ? u.getEmail() : "",
                    b.getCreatedAt()
            );
        }).toList();
    }

    @Transactional
    public Report reportUser(Long reporterId, ReportRequest req) {
        if (reporterId.equals(req.reportedUserId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot report yourself");
        }
        Report report = new Report();
        report.setReporterId(reporterId);
        report.setReportedId(req.reportedUserId());
        report.setEventId(req.eventId());
        report.setReason(req.reason().trim());
        report.setDetails(req.details());
        report.setStatus(Report.Status.OPEN);
        return reportRepository.save(report);
    }

    @Transactional(readOnly = true)
    public List<AdminReportDto> getAllReports() {
        List<Report> reports = reportRepository.findAllByOrderByCreatedAtDesc();
        List<Long> userIds = reports.stream()
                .flatMap(r -> java.util.stream.Stream.of(r.getReporterId(), r.getReportedId()))
                .distinct()
                .toList();
        Map<Long, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        return reports.stream().map(r -> {
            User reporter = users.get(r.getReporterId());
            User reported = users.get(r.getReportedId());
            return new AdminReportDto(
                    r.getId(),
                    r.getReporterId(),
                    reporter != null ? reporter.getFullName() : "User #" + r.getReporterId(),
                    r.getReportedId(),
                    reported != null ? reported.getFullName() : "User #" + r.getReportedId(),
                    reported == null || reported.isEnabled(),
                    r.getEventId(),
                    r.getReason(),
                    r.getDetails(),
                    r.getStatus(),
                    r.getCreatedAt()
            );
        }).toList();
    }

    @Transactional
    public Report updateReportStatus(Long reportId, Report.Status status) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found"));
        report.setStatus(status);
        return reportRepository.save(report);
    }

    @Transactional
    public void setUserEnabled(Long userId, Long adminId, boolean enabled) {
        if (userId.equals(adminId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot suspend your own admin account");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        user.setEnabled(enabled);
        userRepository.save(user);
    }
}
