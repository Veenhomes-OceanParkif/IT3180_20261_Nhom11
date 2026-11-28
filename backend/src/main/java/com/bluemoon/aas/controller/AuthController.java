package com.bluemoon.aas.controller;

import com.bluemoon.aas.dto.*;
import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.aas.service.AuthService;
import com.bluemoon.common.exception.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Controller xác thực – UC-AAS-001
 * WBS 2.1.1
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * POST /api/v1/auth/login
     * UC-AAS-001 – Đăng nhập
     */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        LoginResponse response = authService.login(request, getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(response, "Đăng nhập thành công"));
    }

    /**
     * POST /api/v1/auth/logout
     * UC-AAS-001 LC2 – Đăng xuất
     */
    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> logout(
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        authService.logout(principal.getId(), principal.getUsername(), principal.getRole(), getClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(null, "Đăng xuất thành công"));
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
