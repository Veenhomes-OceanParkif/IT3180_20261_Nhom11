package com.bluemoon.hom.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.hom.dto.*;
import com.bluemoon.hom.service.TemporaryAlertService;
import com.bluemoon.hom.service.TemporaryRecordService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Controller quản lý Tạm trú / Tạm vắng & Cảnh báo hết hạn (UC-HOM-006, UC-HOM-009).
 */
@RestController
@RequestMapping("/api/v1/hom")
@RequiredArgsConstructor
public class TemporaryRecordController {

    private final TemporaryRecordService temporaryRecordService;
    private final TemporaryAlertService temporaryAlertService;

    @GetMapping("/memberships/{membershipId}/temporary-records")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<TemporaryRecordsResponse>> getRecords(@PathVariable Long membershipId) {
        return ResponseEntity.ok(ApiResponse.success(
                temporaryRecordService.getRecords(membershipId),
                "Lấy thông tin tạm trú / tạm vắng thành công"));
    }

    @PostMapping("/memberships/{membershipId}/temporary-residences")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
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
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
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
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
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
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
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

    @GetMapping("/temporary-records/alerts")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<List<TemporaryExpiryAlertResponse>>> getExpiryAlerts(
            @RequestParam(required = false) Integer daysAhead) {
        List<TemporaryExpiryAlertResponse> alerts = temporaryAlertService.getAlerts(daysAhead);
        return ResponseEntity.ok(ApiResponse.success(alerts, "Lấy danh sách cảnh báo hết hạn tạm trú / tạm vắng thành công"));
    }

    @GetMapping("/temporary-records/alerts/config")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> getAlertConfig() {
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("daysAhead", temporaryAlertService.getConfiguredDaysAhead()),
                "Lấy ngưỡng ngày cảnh báo trước thành công"));
    }

    @PutMapping("/temporary-records/alerts/config")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> updateAlertConfig(
            @Valid @RequestBody AlertDaysConfigRequest request) {
        int updated = temporaryAlertService.updateConfiguredDaysAhead(request.getDaysAhead());
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("daysAhead", updated),
                "Cập nhật ngưỡng ngày cảnh báo trước thành công"));
    }
}
