package com.bluemoon.rep.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.rep.dto.ResidentMonthlyReportResponse;
import com.bluemoon.rep.service.ResidentReportService;
import com.bluemoon.rep.service.ResidentReportService.ExportedReportFile;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller Báo cáo tổng hợp nhân khẩu & biến động theo tháng (UC-REP-003, WBS 3.5.2)
 * và Xuất dữ liệu theo biểu mẫu Excel / PDF (UC-REP-004).
 * Phân quyền: RESIDENT_MANAGER và ADMIN (ACCOUNTANT không có quyền -> 403).
 */
@RestController
@RequestMapping("/api/v1/rep/resident-reports")
@RequiredArgsConstructor
public class ResidentReportController {

    private final ResidentReportService residentReportService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<ResidentMonthlyReportResponse>> getMonthlyReport(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false, defaultValue = "FULL_SUMMARY") String reportType,
            @RequestParam(required = false) Integer childMaxAge,
            @RequestParam(required = false) Integer workingMinAge,
            @RequestParam(required = false) Integer workingMaxAge) {

        ResidentMonthlyReportResponse report = residentReportService.generateReport(
                period, year, month, reportType, childMaxAge, workingMinAge, workingMaxAge);
        return ResponseEntity.ok(ApiResponse.success(report, "Tổng hợp báo cáo nhân khẩu thành công"));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER')")
    public ResponseEntity<byte[]> exportMonthlyReport(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false, defaultValue = "FULL_SUMMARY") String reportType,
            @RequestParam(required = false) Integer childMaxAge,
            @RequestParam(required = false) Integer workingMinAge,
            @RequestParam(required = false) Integer workingMaxAge,
            @RequestParam(required = false, defaultValue = "GENERAL") String template,
            @RequestParam(required = false, defaultValue = "XLSX") String format,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpRequest) {

        ExportedReportFile exported = residentReportService.exportReport(
                period, year, month, reportType,
                childMaxAge, workingMinAge, workingMaxAge,
                template, format,
                principal.getId(), principal.getUsername(), principal.getRole(),
                extractClientIp(httpRequest));

        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + exported.filename() + "\"")
                .header("X-Report-Template-Applied", exported.appliedTemplate())
                .contentType(MediaType.parseMediaType(exported.contentType()));

        if (exported.templateFallback()) {
            builder.header("X-Report-Template-Fallback", "true");
        }
        return builder.body(exported.content());
    }

    private static String extractClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
