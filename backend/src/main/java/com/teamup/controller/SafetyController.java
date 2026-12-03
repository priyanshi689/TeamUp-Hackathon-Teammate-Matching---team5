package com.teamup.controller;

import com.teamup.auth.UserPrincipal;
import com.teamup.dto.TeamUpDtos.*;
import com.teamup.model.Block;
import com.teamup.model.Report;
import com.teamup.service.SafetyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SafetyController {

    private final SafetyService safetyService;

    public SafetyController(SafetyService safetyService) {
        this.safetyService = safetyService;
    }

    @GetMapping("/safety/blocks")
    public List<BlockedUserDto> myBlocks(@AuthenticationPrincipal UserPrincipal principal) {
        return safetyService.getMyBlocks(principal.getId());
    }

    @PostMapping("/safety/block")
    public ResponseEntity<Block> blockUser(@Valid @RequestBody BlockRequest req,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(safetyService.blockUser(principal.getId(), req.targetUserId()));
    }

    @DeleteMapping("/safety/block/{targetUserId}")
    public ResponseEntity<Void> unblockUser(@PathVariable Long targetUserId,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        safetyService.unblockUser(principal.getId(), targetUserId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/safety/report")
    public ResponseEntity<Report> reportUser(@Valid @RequestBody ReportRequest req,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(safetyService.reportUser(principal.getId(), req));
    }

    @GetMapping("/admin/reports")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AdminReportDto> listReports() {
        return safetyService.getAllReports();
    }

    @PatchMapping("/admin/reports/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Report updateReport(@PathVariable Long id,
                               @Valid @RequestBody UpdateReportStatusRequest req) {
        return safetyService.updateReportStatus(id, req.status());
    }

    @PatchMapping("/admin/users/{userId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> setUserStatus(@PathVariable Long userId,
                                              @Valid @RequestBody UserStatusRequest req,
                                              @AuthenticationPrincipal UserPrincipal principal) {
        safetyService.setUserEnabled(userId, principal.getId(), req.enabled());
        return ResponseEntity.noContent().build();
    }
}
