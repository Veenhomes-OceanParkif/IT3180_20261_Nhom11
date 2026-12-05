package com.bluemoon.aas.controller;

import com.bluemoon.aas.dto.AuditLogResponse;
import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.aas.service.AuditLogQueryService;
import com.bluemoon.common.exception.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Controller tra cứu, lọc và xuất Excel Nhật ký thao tác – UC-AAS-004 (WBS 3.1.1).
 * Chỉ ADMIN được phép truy cập; không cung cấp API sửa hay xóa (BR-AAS-006).
 */
@RestController
@RequestMapping("/api/v1/admin/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditLogController {

    private final AuditLogQueryService auditLogQueryService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<AuditLogResponse>>> searchAuditLogs(
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String actorUsername,
            @RequestParam(required = false) String actionType,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "DESC") String sortDir) {

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Sort sort = "ASC".equalsIgnoreCase(sortDir)
                ? Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))
                : Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

        Page<AuditLogResponse> result = auditLogQueryService.searchAuditLogs(
                fromDate, toDate, actorUsername, actionType, targetType, keyword,
                PageRequest.of(safePage, safeSize, sort));

        return ResponseEntity.ok(ApiResponse.success(result, "Tra cứu nhật ký thao tác thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AuditLogResponse>> getAuditLogDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                auditLogQueryService.getAuditLogDetail(id),
                "Lấy chi tiết nhật ký thao tác thành công"));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportAuditLogs(
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String actorUsername,
            @RequestParam(required = false) String actionType,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        byte[] bytes = auditLogQueryService.exportAuditLogsExcel(
                fromDate, toDate, actorUsername, actionType, targetType, keyword,
                principal.getId(), principal.getUsername(), principal.getRole(),
                getClientIp(httpRequest));

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"audit-logs.xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    private static String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
