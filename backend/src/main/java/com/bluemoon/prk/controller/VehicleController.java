package com.bluemoon.prk.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.prk.dto.*;
import com.bluemoon.prk.entity.VehicleStatus;
import com.bluemoon.prk.service.VehicleService;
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

import java.util.List;
import java.util.Map;
import java.util.Set;

/** UC-PRK-001 — Quản lý phương tiện. */
@RestController
@RequestMapping("/api/v1/prk/vehicles")
@RequiredArgsConstructor
@PreAuthorize("hasRole('RESIDENT_MANAGER')")
public class VehicleController {
    private final VehicleService vehicleService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<VehicleResponse>>> search(
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) VehicleStatus status,
            @RequestParam(required = false) String plate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        if (!Set.of("id", "unitId", "plateNumber", "vehicleTypeCode", "status", "createdAt", "updatedAt").contains(sortBy)) {
            throw BlueMoonException.badRequest("Trường sắp xếp không hợp lệ");
        }
        if (!"ASC".equalsIgnoreCase(sortDir) && !"DESC".equalsIgnoreCase(sortDir)) {
            throw BlueMoonException.badRequest("Chiều sắp xếp không hợp lệ");
        }
        Sort sort = Sort.by(Sort.Direction.fromString(sortDir), sortBy);
        if (!"id".equals(sortBy)) sort = sort.and(Sort.by("id"));
        return ResponseEntity.ok(ApiResponse.success(
                vehicleService.searchVehicles(unitId, status, plate, pageable(page, size, sort)),
                "Lấy danh sách phương tiện thành công"));
    }

    @GetMapping("/types")
    public ResponseEntity<ApiResponse<List<Map<String, String>>>> types() {
        return ResponseEntity.ok(ApiResponse.success(List.of(
                Map.of("code", "MOTORBIKE", "name", "Xe máy"),
                Map.of("code", "CAR", "name", "Ô tô")), "Lấy danh mục loại xe thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<VehicleResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(vehicleService.getVehicle(id), "Lấy thông tin phương tiện thành công"));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<VehicleResponse>> create(
            @Valid @RequestBody VehicleCreateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                vehicleService.createVehicle(request, principal.getId(), principal.getUsername(),
                        principal.getRole(), http.getRemoteAddr()), "Tạo phương tiện thành công"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<VehicleResponse>> update(
            @PathVariable Long id, @Valid @RequestBody VehicleUpdateRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal, HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.success(
                vehicleService.updateVehicle(id, request, principal.getId(), principal.getUsername(),
                        principal.getRole(), http.getRemoteAddr()), "Cập nhật phương tiện thành công"));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ApiResponse<VehicleResponse>> deactivate(
            @PathVariable Long id, @Valid @RequestBody VehicleStatusChangeRequest request,
            @AuthenticationPrincipal BlueMoonPrincipal principal, HttpServletRequest http) {
        return ResponseEntity.ok(ApiResponse.success(
                vehicleService.deactivateVehicle(id, request, principal.getId(), principal.getUsername(),
                        principal.getRole(), http.getRemoteAddr()), "Ngừng hoạt động phương tiện thành công"));
    }

    @GetMapping("/{id}/status-history")
    public ResponseEntity<ApiResponse<Page<PrkStatusHistoryResponse>>> statusHistory(
            @PathVariable Long id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                vehicleService.getVehicleStatusHistory(id, pageable(page, size, Sort.unsorted())),
                "Lấy lịch sử trạng thái thành công"));
    }

    @GetMapping("/{id}/details-history")
    public ResponseEntity<ApiResponse<Page<VehicleDetailsHistoryResponse>>> detailsHistory(
            @PathVariable Long id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                vehicleService.getVehicleDetailsHistory(id, pageable(page, size, Sort.unsorted())),
                "Lấy lịch sử thông tin thành công"));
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
