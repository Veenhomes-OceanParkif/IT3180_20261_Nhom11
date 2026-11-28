package com.bluemoon.aas.security;

import com.bluemoon.common.exception.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Filter bắt buộc đổi mật khẩu (BR-AAS-004)
 * Tài khoản có mustChangePassword = true chỉ được gọi các API trong ALLOWED_PATHS
 */
@Component
@RequiredArgsConstructor
public class MustChangePasswordFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;

    /** Các path được phép gọi khi mustChangePassword = true */
    private static final Set<String> ALLOWED_PATHS = Set.of(
            "/api/v1/auth/logout",
            "/api/v1/me",
            "/api/v1/me/change-password"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && auth.getPrincipal() instanceof BlueMoonPrincipal principal
                && principal.isMustChangePassword()) {

            String path = request.getRequestURI();
            boolean isAllowed = ALLOWED_PATHS.stream().anyMatch(path::startsWith);

            if (!isAllowed) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                var body = ApiResponse.error(
                        "Bạn phải đổi mật khẩu trước khi sử dụng hệ thống. " +
                        "Vui lòng gọi POST /api/v1/me/change-password.");
                response.getWriter().write(objectMapper.writeValueAsString(body));
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
