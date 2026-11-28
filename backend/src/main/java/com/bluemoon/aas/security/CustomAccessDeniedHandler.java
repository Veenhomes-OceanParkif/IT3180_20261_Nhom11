package com.bluemoon.aas.security;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Xử lý 403 Forbidden – Ghi Audit ACCESS_DENIED
 * FR-AAS-005, FR-AAS-006
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CustomAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;
    private final AuditLogger auditLogger;

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException)
            throws IOException, ServletException {

        // Ghi Audit ACCESS_DENIED
        var auth = SecurityContextHolder.getContext().getAuthentication();
        String actorUsername = (auth != null && auth.getPrincipal() instanceof BlueMoonPrincipal p)
                ? p.getUsername() : "UNKNOWN";
        Long actorId = (auth != null && auth.getPrincipal() instanceof BlueMoonPrincipal p)
                ? p.getId() : null;
        String actorRole = (auth != null && auth.getPrincipal() instanceof BlueMoonPrincipal p)
                ? p.getRole() : null;

        try {
            auditLogger.log(AuditLogRequest.builder()
                    .actorId(actorId)
                    .actorUsername(actorUsername)
                    .actorRole(actorRole)
                    .actionType(AuditActionType.ACCESS_DENIED)
                    .details("URI: " + request.getRequestURI() + " | Method: " + request.getMethod())
                    .clientIp(getClientIp(request))
                    .build());
        } catch (Exception e) {
            log.error("[AccessDenied] Không ghi được audit log: {}", e.getMessage());
        }

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        var body = ApiResponse.error("Bạn không có quyền thực hiện thao tác này");
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
