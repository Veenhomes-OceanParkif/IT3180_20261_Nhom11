package com.bluemoon.fin.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.fin.dto.CollectionPeriodCreateRequest;
import com.bluemoon.fin.dto.CollectionPeriodResponse;
import com.bluemoon.fin.entity.CollectionPeriodStatus;
import com.bluemoon.fin.service.CollectionPeriodService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Controller quản lý Kỳ thu / Đợt đóng góp – UC-FIN-003 (WBS 3.2.3).
 * ACCOUNTANT tạo/mở/đóng kỳ; ADMIN & ACCOUNTANT tra cứu (BR-FIN-009).
 */
@RestController
@RequestMapping("/api/v1/fin/collection-periods")
@RequiredArgsConstructor
public class CollectionPeriodController {

    private final CollectionPeriodService collectionPeriodService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Page<CollectionPeriodResponse>>> search(
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) CollectionPeriodStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Page<CollectionPeriodResponse> result = collectionPeriodService.searchPeriods(
                feeTypeId, status, keyword,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "startDate", "id")));
        return ResponseEntity.ok(ApiResponse.success(result, "Lấy danh sách kỳ thu thành công"));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<CollectionPeriodResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(
                collectionPeriodService.getPeriod(id),
                "Lấy chi tiết kỳ thu thành công"));
    }

    @PostMapping
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<CollectionPeriodResponse>> create(
            @Valid @RequestBody CollectionPeriodCreateRequest req,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        CollectionPeriodResponse res = collectionPeriodService.createPeriod(
                req, principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(res, "Tạo kỳ thu thành công"));
    }

    @PostMapping("/{id}/open")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<CollectionPeriodResponse>> open(
            @PathVariable Long id,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        CollectionPeriodResponse res = collectionPeriodService.openPeriod(
                id, principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.success(res, "Mở kỳ thu thành công"));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<CollectionPeriodResponse>> close(
            @PathVariable Long id,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        CollectionPeriodResponse res = collectionPeriodService.closePeriod(
                id, principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.success(res, "Đóng kỳ thu thành công"));
    }
}
