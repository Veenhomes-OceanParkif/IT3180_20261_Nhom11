package com.bluemoon.hom.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.hom.dto.*;
import com.bluemoon.hom.service.TemporaryRecordService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Controller quản lý Tạm trú / Tạm vắng (UC-HOM-006).
 */
@RestController
@RequestMapping("/api/v1/hom")
@RequiredArgsConstructor
public class TemporaryRecordController {

    private final TemporaryRecordService temporaryRecordService;

    @GetMapping("/memberships/{membershipId}/temporary-records")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<TemporaryRecordsResponse>> getRecords(@PathVariable Long membershipId) {
        return ResponseEntity.ok(ApiResponse.success(
                temporaryRecordService.getRecords(membershipId),
                "Lấy thông tin tạm trú / tạm vắng thành công"));
    }

    @PostMapping("/memberships/{membershipId}/temporary-residences")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<TemporaryRecordsResponse.TemporaryResidenceItem>> addTempResidence(
            @PathVariable Long membershipId,
            @Valid @RequestBody TemporaryResidenceRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        var created = temporaryRecordService.addTemporaryResidence(
                membershipId, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Ghi nhận tạm trú thành công"));
    }

    @PutMapping("/temporary-residences/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<TemporaryRecordsResponse.TemporaryResidenceItem>> updateTempResidence(
            @PathVariable Long id,
            @Valid @RequestBody TemporaryResidenceUpdateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        var updated = temporaryRecordService.updateTemporaryResidence(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật tạm trú thành công"));
    }

    @PostMapping("/memberships/{membershipId}/temporary-absences")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<TemporaryRecordsResponse.TemporaryAbsenceItem>> addTempAbsence(
            @PathVariable Long membershipId,
            @Valid @RequestBody TemporaryAbsenceRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        var created = temporaryRecordService.addTemporaryAbsence(
                membershipId, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Ghi nhận tạm vắng thành công"));
    }

    @PutMapping("/temporary-absences/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<TemporaryRecordsResponse.TemporaryAbsenceItem>> updateTempAbsence(
            @PathVariable Long id,
            @Valid @RequestBody TemporaryAbsenceUpdateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        var updated = temporaryRecordService.updateTemporaryAbsence(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật tạm vắng thành công"));
    }
}
