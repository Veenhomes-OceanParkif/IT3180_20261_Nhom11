package com.bluemoon.fin.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.fin.dto.EndFeePolicyRequest;
import com.bluemoon.fin.dto.FeePolicyCreateRequest;
import com.bluemoon.fin.dto.FeePolicyResponse;
import com.bluemoon.fin.entity.ApplicableUnitType;
import com.bluemoon.fin.service.FeePolicyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Controller quản lý Chính sách tính phí (Fee Policy) – UC-FIN-002 (WBS 3.2.2).
 * Chỉ ADMIN cấu hình (tạo, kết thúc hiệu lực); ACCOUNTANT được phép tra cứu (BR-FIN-009).
 */
@RestController
@RequestMapping("/api/v1/fin")
@RequiredArgsConstructor
public class FeePolicyController {

    private final FeePolicyService feePolicyService;

    @GetMapping("/fee-policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Page<FeePolicyResponse>>> searchPolicies(
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) ApplicableUnitType unitType,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestParam(required = false) LocalDate effectiveOn,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Sort sort = "ASC".equalsIgnoreCase(sortDir)
                ? Sort.by(Sort.Order.asc("effectiveFrom"), Sort.Order.asc("id"))
                : Sort.by(Sort.Order.desc("effectiveFrom"), Sort.Order.desc("id"));

        Page<FeePolicyResponse> result = feePolicyService.searchPolicies(
                feeTypeId, unitType, activeOnly, effectiveOn,
                PageRequest.of(safePage, safeSize, sort));

        return ResponseEntity.ok(ApiResponse.success(result, "Lấy danh sách chính sách tính phí thành công"));
    }

    @GetMapping("/fee-types/{feeTypeId}/policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<List<FeePolicyResponse>>> listPoliciesByFeeType(@PathVariable Long feeTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                feePolicyService.listPoliciesByFeeType(feeTypeId),
                "Lấy lịch sử chính sách của loại khoản thu thành công"));
    }

    @GetMapping("/fee-policies/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<FeePolicyResponse>> getPolicyDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                feePolicyService.getPolicyDetail(id),
                "Lấy chi tiết chính sách tính phí thành công"));
    }

    @PostMapping("/fee-policies")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<FeePolicyResponse>> createPolicy(
            @Valid @RequestBody FeePolicyCreateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        FeePolicyResponse created = feePolicyService.createPolicy(
                request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                FeeTypeController.getClientIp(httpRequest));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Tạo chính sách tính phí thành công"));
    }

    @PatchMapping("/fee-policies/{id}/end")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<FeePolicyResponse>> endPolicy(
            @PathVariable Long id,
            @Valid @RequestBody EndFeePolicyRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        FeePolicyResponse ended = feePolicyService.endPolicy(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                FeeTypeController.getClientIp(httpRequest));

        return ResponseEntity.ok(ApiResponse.success(ended, "Kết thúc hiệu lực chính sách tính phí thành công"));
    }
}
