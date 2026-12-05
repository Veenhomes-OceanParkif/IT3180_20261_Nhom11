package com.bluemoon.rep.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.rep.dto.UnifiedSearchResponse;
import com.bluemoon.rep.service.UnifiedSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller Tra cứu tổng hợp nhiều module – UC-REP-002 (WBS 3.5.1).
 * Cho phép cả 3 vai trò ADMIN, RESIDENT_MANAGER, ACCOUNTANT; phạm vi dữ liệu trả về phụ thuộc vai trò.
 */
@RestController
@RequestMapping("/api/v1/rep")
@RequiredArgsConstructor
public class UnifiedSearchController {

    private final UnifiedSearchService unifiedSearchService;

    @GetMapping("/unified-search")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT_MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<UnifiedSearchResponse>> unifiedSearch(
            @RequestParam String query,
            @AuthenticationPrincipal BlueMoonPrincipal principal) {

        UnifiedSearchResponse res = unifiedSearchService.search(query, principal.getRole());
        String msg = res.isFound()
                ? "Tra cứu tổng hợp thành công"
                : "Không có dữ liệu phù hợp với điều kiện tra cứu";
        return ResponseEntity.ok(ApiResponse.success(res, msg));
    }
}
