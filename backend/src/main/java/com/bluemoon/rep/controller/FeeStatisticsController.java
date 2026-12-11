package com.bluemoon.rep.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.rep.dto.FeeStatisticsResponse;
import com.bluemoon.rep.service.FeeStatisticsService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Controller Thống kê thu phí cơ bản – UC-REP-001 (Sprint 2, FR-REP-001).
 * Phục vụ ACCOUNTANT và ADMIN; RESIDENT_MANAGER không có quyền (403).
 */
@RestController
@RequestMapping("/api/v1/rep/fee-statistics")
@RequiredArgsConstructor
public class FeeStatisticsController {

    private final FeeStatisticsService feeStatisticsService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<FeeStatisticsResponse>> getStatistics(
            @RequestParam(required = false) Long collectionPeriodId,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String status) {
        FeeStatisticsResponse res = feeStatisticsService.getStatistics(
                collectionPeriodId, feeTypeId, fromDate, toDate, status);
        return ResponseEntity.ok(ApiResponse.success(res, "Thống kê thu phí thành công"));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<byte[]> exportStatistics(
            @RequestParam(required = false) Long collectionPeriodId,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        byte[] csv = feeStatisticsService.exportStatisticsCsv(
                collectionPeriodId, feeTypeId, fromDate, toDate, status,
                principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        String filename = "thong-ke-thu-phi" + (collectionPeriodId != null ? "-" + collectionPeriodId : "") + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
