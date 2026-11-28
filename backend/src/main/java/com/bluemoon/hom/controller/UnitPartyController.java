package com.bluemoon.hom.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.hom.dto.EndUnitPartyRequest;
import com.bluemoon.hom.dto.UnitPartyRequest;
import com.bluemoon.hom.dto.UnitPartyResponse;
import com.bluemoon.hom.service.UnitPartyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller quản lý Chủ sở hữu & Người đại diện thuê của căn hộ (UC-HOM-002).
 */
@RestController
@RequestMapping("/api/v1/hom")
@RequiredArgsConstructor
public class UnitPartyController {

    private final UnitPartyService unitPartyService;

    @GetMapping("/units/{unitId}/parties")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<List<UnitPartyResponse>>> listParties(
            @PathVariable Long unitId,
            @AuthenticationPrincipal BlueMoonPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(
                unitPartyService.listParties(unitId, principal.getRole()),
                "Lấy danh sách chủ sở hữu / người đại diện thuê thành công"));
    }

    @PostMapping("/units/{unitId}/parties")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<UnitPartyResponse>> addParty(
            @PathVariable Long unitId,
            @Valid @RequestBody UnitPartyRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        UnitPartyResponse created = unitPartyService.addParty(
                unitId, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Ghi nhận chủ sở hữu / người đại diện thuê thành công"));
    }

    @PutMapping("/unit-parties/{partyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<UnitPartyResponse>> updateParty(
            @PathVariable Long partyId,
            @Valid @RequestBody UnitPartyRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        UnitPartyResponse updated = unitPartyService.updateParty(
                partyId, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật thông tin thành công"));
    }

    @PatchMapping("/unit-parties/{partyId}/end")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<UnitPartyResponse>> endParty(
            @PathVariable Long partyId,
            @Valid @RequestBody EndUnitPartyRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        UnitPartyResponse ended = unitPartyService.endParty(
                partyId, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                HomControllerSupport.getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(ended, "Kết thúc hiệu lực thành công"));
    }
}
