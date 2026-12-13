package com.bluemoon.prk.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.prk.dto.*;
import com.bluemoon.prk.entity.ParkingCardStatus;
import com.bluemoon.prk.service.ParkingCardService;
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

/** UC-PRK-003 — Quản lý thẻ xe. */
@RestController
@RequestMapping("/api/v1/prk/cards")
@RequiredArgsConstructor
@PreAuthorize("hasRole('RESIDENT_MANAGER')")
public class ParkingCardController {
    private final ParkingCardService service;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ParkingCardResponse>>> search(
            @RequestParam(required = false) Long vehicleId,
            @RequestParam(required = false) Long registrationId,
            @RequestParam(required = false) ParkingCardStatus status,
            @RequestParam(required = false) String cardNumber,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "issuedAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        if (!Set.of("id", "cardNumber", "vehicleId", "registrationId", "status", "issuedAt",
                "createdAt", "updatedAt").contains(sortBy))
            throw BlueMoonException.badRequest("Trường sắp xếp không hợp lệ");
        if (!"ASC".equalsIgnoreCase(sortDir) && !"DESC".equalsIgnoreCase(sortDir))
            throw BlueMoonException.badRequest("Chiều sắp xếp không hợp lệ");
        Sort sort = Sort.by(Sort.Direction.fromString(sortDir), sortBy);
        if (!"id".equals(sortBy)) sort = sort.and(Sort.by(Sort.Direction.fromString(sortDir), "id"));
        return ResponseEntity.ok(ApiResponse.success(service.search(vehicleId, registrationId, status,
                cardNumber, pageable(page, size, sort)), "Lấy danh sách thẻ thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ParkingCardResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(service.get(id), "Lấy thông tin thẻ thành công"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ParkingCardResponse>> issue(@Valid @RequestBody ParkingCardIssueRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal p, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.issue(request, p.getId(), p.getUsername(), p.getRole(), http.getRemoteAddr()),
                "Cấp thẻ xe thành công"));
    }

    @PostMapping("/{id}/revoke")
    public ResponseEntity<ApiResponse<ParkingCardResponse>> revoke(@PathVariable Long id,
            @Valid @RequestBody ParkingCardRevokeRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal p, HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.success(service.revoke(id, request, p.getId(), p.getUsername(),
                p.getRole(), http.getRemoteAddr()), "Thu hồi thẻ thành công"));
    }

    @PostMapping("/{id}/disable")
    public ResponseEntity<ApiResponse<ParkingCardResponse>> disable(@PathVariable Long id,
            @Valid @RequestBody ParkingCardDisableRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal p, HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.success(service.disable(id, request, p.getId(), p.getUsername(),
                p.getRole(), http.getRemoteAddr()), "Cập nhật trạng thái thẻ thành công"));
    }

    @PostMapping("/{id}/replace")
    public ResponseEntity<ApiResponse<ParkingCardResponse>> replace(@PathVariable Long id,
            @Valid @RequestBody ParkingCardReplaceRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal p, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                service.replace(id, request, p.getId(), p.getUsername(), p.getRole(), http.getRemoteAddr()),
                "Cấp lại thẻ xe thành công"));
    }

    @GetMapping("/{id}/status-history")
    public ResponseEntity<ApiResponse<Page<PrkStatusHistoryResponse>>> history(@PathVariable Long id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(service.history(id, pageable(page, size, Sort.unsorted())),
                "Lấy lịch sử thẻ thành công"));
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
