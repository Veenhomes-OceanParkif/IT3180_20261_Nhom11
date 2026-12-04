package com.bluemoon.hom.controller;

import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.hom.dto.ResidentHistoryResponse;
import com.bluemoon.hom.service.ResidentHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Controller xem lịch sử biến động nhân khẩu (UC-HOM-008).
 */
@RestController
@RequestMapping("/api/v1/hom")
@RequiredArgsConstructor
public class ResidentHistoryController {

    private final ResidentHistoryService residentHistoryService;

    @GetMapping("/histories")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<Page<ResidentHistoryResponse>>> searchHistories(
            @RequestParam(required = false) Long residentId,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String eventType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "occurredOn") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        Page<ResidentHistoryResponse> res = residentHistoryService.searchHistories(
                residentId, householdId, fromDate, toDate, eventType,
                HomControllerSupport.pageable(page, size, sortBy, sortDir));
        return ResponseEntity.ok(ApiResponse.success(res, "Lấy lịch sử biến động nhân khẩu thành công"));
    }

    @GetMapping("/residents/{residentId}/histories")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<Page<ResidentHistoryResponse>>> getResidentHistories(
            @PathVariable Long residentId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String eventType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<ResidentHistoryResponse> res = residentHistoryService.searchHistories(
                residentId, null, fromDate, toDate, eventType,
                HomControllerSupport.pageable(page, size, "occurredOn", "DESC"));
        return ResponseEntity.ok(ApiResponse.success(res, "Lấy lịch sử biến động của nhân khẩu thành công"));
    }

    @GetMapping("/households/{householdId}/histories")
    @PreAuthorize("hasRole('RESIDENT_MANAGER')")
    public ResponseEntity<ApiResponse<Page<ResidentHistoryResponse>>> getHouseholdHistories(
            @PathVariable Long householdId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String eventType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<ResidentHistoryResponse> res = residentHistoryService.searchHistories(
                null, householdId, fromDate, toDate, eventType,
                HomControllerSupport.pageable(page, size, "occurredOn", "DESC"));
        return ResponseEntity.ok(ApiResponse.success(res, "Lấy lịch sử biến động của hộ gia đình thành công"));
    }
}
