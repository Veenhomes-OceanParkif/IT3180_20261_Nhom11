package com.bluemoon.rep.export;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.rep.export.ReportExportService.CatalogEntry;
import com.bluemoon.rep.export.ReportExportService.ExportResult;
import com.bluemoon.rep.export.ReportExportService.Format;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Xuất dữ liệu báo cáo theo biểu mẫu – UC-REP-004 (WBS 3.5.3).
 * Mọi vai trò đã đăng nhập gọi được; quyền xuất từng loại báo cáo do ReportProvider quyết định (403 nếu không đủ quyền).
 */
@RestController
@RequestMapping("/api/v1/rep/exports")
@RequiredArgsConstructor
public class ReportExportController {

    private final ReportExportService exportService;

    @GetMapping("/catalog")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT', 'RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<List<CatalogEntry>>> catalog(@AuthenticationPrincipal BlueMoonPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success(exportService.catalog(principal.getRole()),
                "Danh mục báo cáo có thể xuất"));
    }

    /** Các tham số lọc riêng của từng báo cáo (collectionPeriodId, status, ...) được truyền thẳng trong query string. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT', 'RESIDENT_MANAGER')")
    public ResponseEntity<byte[]> export(@RequestParam String reportType,
                                         @RequestParam(required = false) String templateCode,
                                         @RequestParam Format format,
                                         @RequestParam Map<String, String> allParams,
                                         @AuthenticationPrincipal BlueMoonPrincipal principal,
                                         HttpServletRequest httpReq) {
        Map<String, String> filters = new LinkedHashMap<>(allParams);
        filters.keySet().removeAll(List.of("reportType", "templateCode", "format"));

        ExportResult r = exportService.export(reportType, templateCode, format, filters,
                principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());

        ResponseEntity.BodyBuilder b = ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(r.filename(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(r.contentType()));
        if (r.notice() != null) {   // header chỉ ASCII nên mã hóa phần trăm
            b.header("X-Report-Notice", URLEncoder.encode(r.notice(), StandardCharsets.UTF_8));
        }
        return b.body(r.content());
    }
}
