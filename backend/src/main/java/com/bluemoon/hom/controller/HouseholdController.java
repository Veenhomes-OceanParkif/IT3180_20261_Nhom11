package com.bluemoon.hom.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.hom.dto.*;
import com.bluemoon.hom.entity.HouseholdStatus;
import com.bluemoon.hom.service.HouseholdService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Controller quản lý Hộ gia đình và Chủ hộ (UC-HOM-003, UC-HOM-004, UC-HOM-007).
 */
@RestController
@RequestMapping("/api/v1/hom/households")
@RequiredArgsConstructor
public class HouseholdController {

    private final HouseholdService householdService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Page<HouseholdResponse>>> searchHouseholds(
            @RequestParam(required = false) HouseholdStatus status,
            @RequestParam(required = false) String unitCode,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        Page<HouseholdResponse> result = householdService.searchHouseholds(
                status, unitCode, keyword,
                HomControllerSupport.pageable(page, size, sortBy, sortDir));
        return ResponseEntity.ok(ApiResponse.success(result, "Lấy danh sách hộ gia đình thành công"));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<HouseholdResponse>> getHouseholdDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal BlueMoonPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(
                householdService.getHouseholdDetail(id, principal.getRole()),
                "Lấy thông tin chi tiết hộ gia đình thành công"));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<HouseholdResponse>> createHousehold(
            @Valid @RequestBody HouseholdCreateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        HouseholdResponse created = householdService.createHousehold(
                request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Tạo hộ gia đình thành công"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<HouseholdResponse>> updateHousehold(
            @PathVariable Long id,
            @Valid @RequestBody HouseholdUpdateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        HouseholdResponse updated = householdService.updateHousehold(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật hộ gia đình thành công"));
    }

    @PostMapping("/{id}/change-head")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<HouseholdResponse>> changeHead(
            @PathVariable Long id,
            @Valid @RequestBody ChangeHeadRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        HouseholdResponse res = householdService.changeHead(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(res, "Thay đổi chủ hộ thành công"));
    }

    @PostMapping("/{id}/end")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<HouseholdResponse>> endHousehold(
            @PathVariable Long id,
            @Valid @RequestBody EndHouseholdRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        HouseholdResponse res = householdService.endHousehold(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(res, "Kết thúc cư trú hộ gia đình thành công"));
    }
}
