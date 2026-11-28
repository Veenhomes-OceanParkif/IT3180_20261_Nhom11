package com.bluemoon.aas.controller;

import com.bluemoon.aas.dto.*;
import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.aas.service.AccountManagementService;
import com.bluemoon.common.exception.ApiResponse;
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

/**
 * Controller quản lý tài khoản – UC-AAS-003
 * WBS 2.1.2 – Chỉ ADMIN
 */
@RestController
@RequestMapping("/api/v1/admin/accounts")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AccountController {

    private final AccountManagementService accountManagementService;

    /**
     * GET /api/v1/admin/accounts
     * Danh sách tài khoản có phân trang, tìm theo keyword, lọc theo role/status
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Page<AccountResponse>>> getAccounts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        Sort sort = sortDir.equalsIgnoreCase("ASC") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        PageRequest pageable = PageRequest.of(page, size, sort);

        Page<AccountResponse> accounts = accountManagementService.getAccounts(keyword, role, status, pageable);
        return ResponseEntity.ok(ApiResponse.success(accounts, "Lấy danh sách tài khoản thành công"));
    }

    /**
     * GET /api/v1/admin/accounts/{id}
     * Chi tiết tài khoản
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AccountResponse>> getAccountById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                accountManagementService.getAccountById(id),
                "Lấy thông tin tài khoản thành công"));
    }

    /**
     * POST /api/v1/admin/accounts
     * Tạo tài khoản mới – UC-AAS-003, FR-AAS-005
     */
    @PostMapping
    public ResponseEntity<ApiResponse<AccountResponse>> createAccount(
            @Valid @RequestBody CreateAccountRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        AccountResponse created = accountManagementService.createAccount(
                request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                getClientIp(httpRequest));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Tạo tài khoản thành công"));
    }

    /**
     * PUT /api/v1/admin/accounts/{id}
     * Cập nhật tài khoản – UC-AAS-003 LC1
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AccountResponse>> updateAccount(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAccountRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        AccountResponse updated = accountManagementService.updateAccount(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                getClientIp(httpRequest));

        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật tài khoản thành công"));
    }

    /**
     * PATCH /api/v1/admin/accounts/{id}/status
     * Khóa / kích hoạt tài khoản – UC-AAS-003 LC2, FR-AAS-007
     */
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<AccountResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStatusRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        AccountResponse updated = accountManagementService.updateStatus(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                getClientIp(httpRequest));

        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật trạng thái tài khoản thành công"));
    }

    /**
     * POST /api/v1/admin/accounts/{id}/unlock
     * Mở khóa tài khoản LOCKED – UC-AAS-003 LC3
     */
    @PostMapping("/{id}/unlock")
    public ResponseEntity<ApiResponse<AccountResponse>> unlockAccount(
            @PathVariable Long id,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        AccountResponse unlocked = accountManagementService.unlockAccount(
                id,
                principal.getId(), principal.getUsername(), principal.getRole(),
                getClientIp(httpRequest));

        return ResponseEntity.ok(ApiResponse.success(unlocked, "Mở khóa tài khoản thành công"));
    }

    /**
     * POST /api/v1/admin/accounts/{id}/reset-password
     * Đặt lại mật khẩu tạm thời – UC-AAS-003 LC4
     */
    @PostMapping("/{id}/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody ResetPasswordRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        accountManagementService.resetPassword(
                id, request,
                principal.getId(), principal.getUsername(), principal.getRole(),
                getClientIp(httpRequest));

        return ResponseEntity.ok(ApiResponse.success(null,
                "Đặt lại mật khẩu thành công. Người dùng phải đổi mật khẩu khi đăng nhập lần tiếp theo."));
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
