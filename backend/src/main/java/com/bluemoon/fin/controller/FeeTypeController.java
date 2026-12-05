package com.bluemoon.fin.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.fin.dto.FeeTypeCreateRequest;
import com.bluemoon.fin.dto.FeeTypeResponse;
import com.bluemoon.fin.dto.FeeTypeUpdateRequest;
import com.bluemoon.fin.entity.FeeCategory;
import com.bluemoon.fin.service.FeeTypeService;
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
 * Controller danh mục Loại khoản thu – UC-FIN-001 (BR-FIN-009).
 * ACCOUNTANT thêm/sửa/ngừng sử dụng; ADMIN và ACCOUNTANT được tra cứu để cấu hình chính sách & kỳ thu.
 */
@RestController
@RequestMapping("/api/v1/fin/fee-types")
@RequiredArgsConstructor
public class FeeTypeController {

    private final FeeTypeService feeTypeService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<List<FeeTypeResponse>>> listFeeTypes(
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(required = false) FeeCategory category,
            @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(ApiResponse.success(
                feeTypeService.listFeeTypes(includeInactive, category, keyword),
                "Lấy danh sách loại khoản thu thành công"));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<FeeTypeResponse>> getFeeType(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                feeTypeService.getFeeType(id),
                "Lấy thông tin loại khoản thu thành công"));
    }

    @PostMapping
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<FeeTypeResponse>> createFeeType(
            @Valid @RequestBody FeeTypeCreateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        FeeTypeResponse created = feeTypeService.createFeeType(
                request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                getClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Tạo loại khoản thu thành công"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<FeeTypeResponse>> updateFeeType(
            @PathVariable Long id,
            @Valid @RequestBody FeeTypeUpdateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        FeeTypeResponse updated = feeTypeService.updateFeeType(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật loại khoản thu thành công"));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<FeeTypeResponse>> deactivateFeeType(
            @PathVariable Long id,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {
        FeeTypeResponse res = feeTypeService.deactivateFeeType(
                id,
                principal.getId(), principal.getUsername(), principal.getRole(),
                getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(res, "Ngừng sử dụng loại khoản thu thành công"));
    }

    static String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
