package com.bluemoon.prk.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.prk.dto.*;
import com.bluemoon.prk.entity.RegistrationStatus;
import com.bluemoon.prk.service.VehicleRegistrationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Set;

/** UC-PRK-002 — Quản lý đăng ký xe. */
@RestController
@RequestMapping("/api/v1/prk/registrations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('RESIDENT_MANAGER')")
public class VehicleRegistrationController {
    private final VehicleRegistrationService registrationService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<VehicleRegistrationResponse>>> search(
            @RequestParam(required = false) Long vehicleId,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) RegistrationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        if (!Set.of("id", "vehicleId", "unitId", "status", "createdAt", "updatedAt",
                "effectiveFrom", "effectiveTo").contains(sortBy)) {
            throw BlueMoonException.badRequest("Trường sắp xếp không hợp lệ");
        }
        if (!"ASC".equalsIgnoreCase(sortDir) && !"DESC".equalsIgnoreCase(sortDir)) {
            throw BlueMoonException.badRequest("Chiều sắp xếp không hợp lệ");
        }
        Sort sort = Sort.by(Sort.Direction.fromString(sortDir), sortBy);
        if (!"id".equals(sortBy)) sort = sort.and(Sort.by(Sort.Direction.fromString(sortDir), "id"));
        return ResponseEntity.ok(ApiResponse.success(
                registrationService.searchRegistrations(vehicleId, unitId, status, pageable(page, size, sort)),
                "Lấy danh sách đăng ký thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<VehicleRegistrationResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(registrationService.getRegistration(id),
                "Lấy thông tin đăng ký thành công"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<VehicleRegistrationResponse>> create(
            @Valid @RequestBody VehicleRegistrationCreateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                registrationService.createRegistration(request, principal.getId(), principal.getUsername(),
                        principal.getRole(), http.getRemoteAddr()), "Tiếp nhận đăng ký thành công"));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<VehicleRegistrationResponse>> approve(
            @PathVariable Long id, @Valid @RequestBody VehicleRegistrationApproveRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal, HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.success(
                registrationService.approveRegistration(id, request, principal.getId(), principal.getUsername(),
                        principal.getRole(), http.getRemoteAddr()), "Phê duyệt đăng ký thành công"));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<VehicleRegistrationResponse>> reject(
            @PathVariable Long id, @Valid @RequestBody VehicleRegistrationRejectRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal, HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.success(
                registrationService.rejectRegistration(id, request, principal.getId(), principal.getUsername(),
                        principal.getRole(), http.getRemoteAddr()), "Từ chối đăng ký thành công"));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<VehicleRegistrationResponse>> cancel(
            @PathVariable Long id, @Valid @RequestBody VehicleRegistrationCancelRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal, HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.success(
                registrationService.cancelRegistration(id, request, principal.getId(), principal.getUsername(),
                        principal.getRole(), http.getRemoteAddr()), "Hủy đăng ký thành công"));
    }

    @GetMapping("/{id}/status-history")
    public ResponseEntity<ApiResponse<Page<PrkStatusHistoryResponse>>> history(
            @PathVariable Long id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                registrationService.getRegistrationHistory(id, pageable(page, size, Sort.unsorted())),
                "Lấy lịch sử đăng ký thành công"));
    }

    private Pageable pageable(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > 100)
            throw BlueMoonException.badRequest("Trang phải >= 0 và kích thước trang từ 1 đến 100");
        return PageRequest.of(page, size, sort);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ApiResponse<Void>> invalidInput(Exception ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error("Kiểu dữ liệu hoặc định dạng yêu cầu không hợp lệ"));
    }
}
