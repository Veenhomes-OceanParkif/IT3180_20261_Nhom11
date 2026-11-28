package com.bluemoon.hom.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.hom.dto.UnitCreateRequest;
import com.bluemoon.hom.dto.UnitResponse;
import com.bluemoon.hom.dto.UnitUpdateRequest;
import com.bluemoon.hom.entity.UnitType;
import com.bluemoon.hom.service.UnitService;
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

import java.math.BigDecimal;

/**
 * Controller quản lý Căn hộ / Unit (UC-HOM-001, UC-HOM-007).
 */
@RestController
@RequestMapping("/api/v1/hom/units")
@RequiredArgsConstructor
public class UnitController {

    private final UnitService unitService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Page<UnitResponse>>> searchUnits(
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(required = false) UnitType unitType,
            @RequestParam(required = false) Integer floorNumber,
            @RequestParam(required = false) BigDecimal minArea,
            @RequestParam(required = false) BigDecimal maxArea,
            @RequestParam(required = false) Boolean occupied,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "unitCode") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir) {

        Page<UnitResponse> result = unitService.searchUnits(
                includeInactive, unitType, floorNumber, minArea, maxArea, occupied, keyword,
                HomControllerSupport.pageable(page, size, sortBy, sortDir));
        return ResponseEntity.ok(ApiResponse.success(result, "Lấy danh sách căn hộ thành công"));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<byte[]> exportUnits(
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(required = false) UnitType unitType,
            @RequestParam(required = false) Integer floorNumber,
            @RequestParam(required = false) BigDecimal minArea,
            @RequestParam(required = false) BigDecimal maxArea,
            @RequestParam(required = false) Boolean occupied,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        byte[] bytes = unitService.exportUnitsExcel(
                includeInactive, unitType, floorNumber, minArea, maxArea, occupied, keyword,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"units.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<UnitResponse>> getUnitDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal BlueMoonPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(
                unitService.getUnitDetail(id, principal.getRole()),
                "Lấy thông tin căn hộ thành công"));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<UnitResponse>> createUnit(
            @Valid @RequestBody UnitCreateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        UnitResponse created = unitService.createUnit(
                request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Tạo căn hộ thành công"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<UnitResponse>> updateUnit(
            @PathVariable Long id,
            @Valid @RequestBody UnitUpdateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        UnitResponse updated = unitService.updateUnit(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật căn hộ thành công"));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<UnitResponse>> deactivateUnit(
            @PathVariable Long id,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        UnitResponse res = unitService.deactivateUnit(
                id,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(res, "Ngừng sử dụng căn hộ thành công"));
    }
}
