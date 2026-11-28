package com.bluemoon.aas.controller;

import com.bluemoon.aas.dto.*;
import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.aas.service.ProfileService;
import com.bluemoon.common.exception.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Controller thông tin cá nhân – UC-AAS-002, FR-AAS-010
 * WBS 2.1.1
 */
@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    /**
     * GET /api/v1/me
     * Xem thông tin cá nhân
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getProfile(
            @AuthenticationPrincipal BlueMoonPrincipal principal) {

        return ResponseEntity.ok(ApiResponse.success(
                profileService.getProfile(principal.getId()),
                "Lấy thông tin cá nhân thành công"));
    }

    /**
     * PUT /api/v1/me
     * Cập nhật thông tin cá nhân (fullName, phone, email)
     * Không cho sửa username, role, status
     */
    @PutMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateProfile(
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request,
            HttpServletRequest httpRequest) {

        UserProfileResponse updated = profileService.updateProfile(
                principal.getId(), principal.getUsername(), principal.getRole(),
                request, getClientIp(httpRequest));

        return ResponseEntity.ok(ApiResponse.success(updated, "Cập nhật thông tin cá nhân thành công"));
    }

    /**
     * POST /api/v1/me/change-password
     * Đổi mật khẩu – UC-AAS-002, FR-AAS-003, FR-AAS-004
     * Trả JWT mới sau khi đổi thành công
     */
    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<LoginResponse>> changePassword(
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest) {

        LoginResponse response = profileService.changePassword(
                principal.getId(), principal.getUsername(), principal.getRole(),
                request, getClientIp(httpRequest));

        return ResponseEntity.ok(ApiResponse.success(response, "Đổi mật khẩu thành công. Token mới đã được cấp."));
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
