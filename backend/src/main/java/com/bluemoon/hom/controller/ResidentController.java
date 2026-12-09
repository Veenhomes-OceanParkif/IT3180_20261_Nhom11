package com.bluemoon.hom.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.hom.dto.*;
import com.bluemoon.hom.entity.ResidenceType;
import com.bluemoon.hom.entity.ResidentLifecycleStatus;
import com.bluemoon.hom.service.ResidentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Controller quản lý & tra cứu Nhân khẩu (UC-HOM-005, UC-HOM-007).
 */
@RestController
@RequestMapping("/api/v1/hom")
@RequiredArgsConstructor
public class ResidentController {

    private final ResidentService residentService;

    @GetMapping("/residents")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Page<ResidentResponse>>> searchResidents(
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) String nationalId,
            @RequestParam(required = false) ResidentLifecycleStatus lifecycleStatus,
            @RequestParam(required = false) String unitCode,
            @RequestParam(required = false) Integer floorNumber,
            @RequestParam(required = false) ResidenceType residenceType,
            @RequestParam(required = false) String relationshipToHead,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "fullName") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir,
            @AuthenticationPrincipal BlueMoonPrincipal principal) {
        Page<ResidentResponse> res = residentService.searchResidents(
                fullName, nationalId, lifecycleStatus, unitCode, floorNumber, residenceType, relationshipToHead,
                HomControllerSupport.pageable(page, size, sortBy, sortDir),
                principal.getRole());
        return ResponseEntity.ok(ApiResponse.success(res, "Tra cứu nhân khẩu thành công"));
    }

    @GetMapping("/residents/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<byte[]> exportResidents(
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) String nationalId,
            @RequestParam(required = false) ResidentLifecycleStatus lifecycleStatus,
            @RequestParam(required = false) String unitCode,
            @RequestParam(required = false) Integer floorNumber,
            @RequestParam(required = false) ResidenceType residenceType,
            @RequestParam(required = false) String relationshipToHead,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        byte[] bytes = residentService.exportResidentsExcel(
                fullName, nationalId, lifecycleStatus, unitCode, floorNumber, residenceType, relationshipToHead,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"residents.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @GetMapping("/residents/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<ResidentResponse>> getResidentDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal BlueMoonPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(
                residentService.getResidentDetail(id, principal.getRole()),
                "Lấy thông tin nhân khẩu thành công"));
    }

    @PostMapping("/households/{householdId}/residents")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<ResidentResponse>> addResident(
            @PathVariable Long householdId,
            @Valid @RequestBody ResidentCreateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        ResidentResponse created = residentService.addResident(
                householdId, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Thêm nhân khẩu thành công"));
    }

    @PutMapping("/residents/{id}")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<ResidentResponse>> updateResident(
            @PathVariable Long id,
            @Valid @RequestBody ResidentUpdateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        ResidentResponse updated = residentService.updateResident(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật nhân khẩu thành công"));
    }

    @PostMapping("/residents/{id}/lifecycle")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<ResidentResponse>> changeLifecycle(
            @PathVariable Long id,
            @Valid @RequestBody ResidentLifecycleRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        ResidentResponse res = residentService.changeLifecycle(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(res, "Cập nhật trạng thái nhân khẩu thành công"));
    }

    @PostMapping("/residents/{id}/transfer")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<ResidentResponse>> transferResident(
            @PathVariable Long id,
            @Valid @RequestBody ResidentTransferRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        ResidentResponse res = residentService.transferResident(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(res, "Chuyển hộ nhân khẩu thành công"));
    }
}
