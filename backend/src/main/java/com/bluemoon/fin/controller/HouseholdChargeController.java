package com.bluemoon.fin.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.fin.dto.GenerateChargesPreviewResponse;
import com.bluemoon.fin.dto.GenerateChargesResponse;
import com.bluemoon.fin.dto.HouseholdChargeResponse;
import com.bluemoon.fin.entity.ChargeStatus;
import com.bluemoon.fin.service.HouseholdChargeService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Controller sinh và quản lý Nghĩa vụ thu của hộ – UC-FIN-004 (WBS 3.2.4).
 */
@RestController
@RequestMapping("/api/v1/fin")
@RequiredArgsConstructor
public class HouseholdChargeController {

    private final HouseholdChargeService householdChargeService;

    @GetMapping("/collection-periods/{periodId}/charges/preview")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<GenerateChargesPreviewResponse>> previewCharges(@PathVariable Long periodId) {
        return ResponseEntity.ok(ApiResponse.success(
                householdChargeService.previewForPeriod(periodId),
                "Xem trước danh sách nghĩa vụ thu thành công"));
    }

    @PostMapping("/collection-periods/{periodId}/charges/generate")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<GenerateChargesResponse>> generateCharges(
            @PathVariable Long periodId,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        GenerateChargesResponse res = householdChargeService.generateForPeriod(
                periodId, principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.success(res, "Sinh nghĩa vụ thu thành công"));
    }

    @GetMapping("/charges")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Page<HouseholdChargeResponse>>> searchCharges(
            @RequestParam(required = false) Long collectionPeriodId,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) ChargeStatus status,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Page<HouseholdChargeResponse> result = householdChargeService.searchCharges(
                collectionPeriodId, feeTypeId, householdId, unitId, status, fromDate, toDate, keyword,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "id")));
        return ResponseEntity.ok(ApiResponse.success(result, "Lấy danh sách nghĩa vụ thu thành công"));
    }

    @GetMapping("/charges/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<HouseholdChargeResponse>> getCharge(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                householdChargeService.getCharge(id),
                "Lấy chi tiết nghĩa vụ thu thành công"));
    }

    @PostMapping("/charges/{id}/cancel")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<HouseholdChargeResponse>> cancelCharge(
            @PathVariable Long id,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        HouseholdChargeResponse res = householdChargeService.cancelCharge(
                id, reason, principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.success(res, "Hủy nghĩa vụ thu thành công"));
    }

    @PostMapping("/charges/{id}/regenerate")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<HouseholdChargeResponse>> regenerateCharge(
            @PathVariable Long id,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        HouseholdChargeResponse res = householdChargeService.regenerateCharge(
                id, reason, principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.success(res, "Hủy và sinh lại nghĩa vụ thu thành công"));
    }
}
