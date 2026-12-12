package com.bluemoon.fin.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.fin.dto.ChargeStatementResponse;
import com.bluemoon.fin.service.ChargeStatementService;
import com.bluemoon.fin.service.ChargeStatementService.ExportFile;
import com.bluemoon.fin.service.ChargeStatementService.Format;
import com.bluemoon.fin.service.ChargeStatementService.Mode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Lập bảng kê / thông báo thu phí – UC-FIN-008 (WBS 3.2.8).
 * Phục vụ ACCOUNTANT (và ADMIN, giống các API FIN chỉ đọc khác); RESIDENT_MANAGER nhận 403.
 */
@RestController
@RequestMapping("/api/v1/fin/statements")
@RequiredArgsConstructor
public class ChargeStatementController {

    private final ChargeStatementService statementService;

    @GetMapping("/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<ChargeStatementResponse>> preview(
            @RequestParam Long collectionPeriodId,
            @RequestParam(required = false) List<Long> householdIds) {
        return ResponseEntity.ok(ApiResponse.success(
                statementService.buildStatement(collectionPeriodId, householdIds),
                "Lập bản xem trước bảng kê thành công"));
    }

    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<byte[]> export(
            @RequestParam Long collectionPeriodId,
            @RequestParam(required = false) List<Long> householdIds,
            @RequestParam Format format,
            @RequestParam(defaultValue = "NOTICE") Mode mode,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        ExportFile file = statementService.export(collectionPeriodId, householdIds, format, mode,
                principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.filename(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.content());
    }
}
