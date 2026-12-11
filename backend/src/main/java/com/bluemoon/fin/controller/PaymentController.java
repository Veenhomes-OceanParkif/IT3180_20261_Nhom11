package com.bluemoon.fin.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.fin.dto.PaymentRecordRequest;
import com.bluemoon.fin.dto.PaymentTransactionResponse;
import com.bluemoon.fin.dto.PaymentVoidRequest;
import com.bluemoon.fin.entity.PaymentStatus;
import com.bluemoon.fin.service.PaymentService;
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

import java.util.List;

/**
 * Controller ghi nhận thanh toán (UC-FIN-005) và hủy giao dịch VOIDED (UC-FIN-006).
 */
@RestController
@RequestMapping("/api/v1/fin/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PaymentTransactionResponse>> recordPayment(
            @Valid @RequestBody PaymentRecordRequest req,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        PaymentTransactionResponse res = paymentService.recordPayment(
                req, principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(res, "Ghi nhận thanh toán thành công"));
    }

    @PostMapping("/{id}/void")
    @PreAuthorize("hasRole('ACCOUNTANT')")
    public ResponseEntity<ApiResponse<PaymentTransactionResponse>> voidPayment(
            @PathVariable Long id,
            @Valid @RequestBody PaymentVoidRequest req,
            @AuthenticationPrincipal BlueMoonPrincipal principal,
            HttpServletRequest httpReq) {
        PaymentTransactionResponse res = paymentService.voidPayment(
                id, req, principal.getId(), principal.getUsername(), principal.getRole(), httpReq.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.success(res, "Hủy giao dịch thanh toán thành công"));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<Page<PaymentTransactionResponse>>> searchPayments(
            @RequestParam(required = false) Long householdChargeId,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Page<PaymentTransactionResponse> result = paymentService.searchPayments(
                householdChargeId, status, keyword,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "paidAt", "id")));
        return ResponseEntity.ok(ApiResponse.success(result, "Lấy lịch sử giao dịch thanh toán thành công"));
    }

    @GetMapping("/by-charge/{chargeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ResponseEntity<ApiResponse<List<PaymentTransactionResponse>>> getByCharge(@PathVariable Long chargeId) {
        return ResponseEntity.ok(ApiResponse.success(
                paymentService.getPaymentsByCharge(chargeId),
                "Lấy lịch sử giao dịch của nghĩa vụ thu thành công"));
    }
}
