package com.bluemoon.fin.controller;

import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.fin.dto.ChargeDetailWithHistoryResponse;
import com.bluemoon.fin.dto.DebtSummaryResponse;
import com.bluemoon.fin.entity.ChargeStatus;
import com.bluemoon.fin.service.DebtTrackingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Controller theo dõi và tra cứu công nợ, lịch sử thu – UC-FIN-007 (WBS 3.2.7).
 */
@RestController
@RequestMapping("/api/v1/fin/debts")
@RequiredArgsConstructor
public class DebtTrackingController {

    private final DebtTrackingService debtTrackingService;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<DebtSummaryResponse>> getDebtSummary(
            @RequestParam(required = false) Long collectionPeriodId,
            @RequestParam(required = false) Long feeTypeId,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) ChargeStatus status,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String keyword) {
        DebtSummaryResponse summary = debtTrackingService.getDebtSummary(
                collectionPeriodId, feeTypeId, householdId, unitId, status, fromDate, toDate, keyword);
        return ResponseEntity.ok(ApiResponse.success(summary, "Tra cứu tổng hợp công nợ thành công"));
    }

    @GetMapping("/charges/{chargeId}/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<ChargeDetailWithHistoryResponse>> getChargeHistory(@PathVariable Long chargeId) {
        return ResponseEntity.ok(ApiResponse.success(
                debtTrackingService.getChargeHistory(chargeId),
                "Lấy chi tiết công nợ và lịch sử giao dịch thành công"));
    }
}
