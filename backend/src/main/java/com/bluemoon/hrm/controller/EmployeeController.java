package com.bluemoon.hrm.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.hrm.dto.EmployeeCreateRequest;
import com.bluemoon.hrm.dto.EmployeeResponse;
import com.bluemoon.hrm.dto.EmployeeUpdateRequest;
import com.bluemoon.hrm.entity.EmploymentStatus;
import com.bluemoon.hrm.service.EmployeeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** UC-HRM-001. Chỉ ADMIN (BR-HRM-002). */
@RestController
@RequestMapping("/api/v1/hrm/employees")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeResponse>> create(@Valid @RequestBody EmployeeCreateRequest req,
                                                                @AuthenticationPrincipal BlueMoonPrincipal principal,
                                                                HttpServletRequest request) {
        EmployeeResponse data = employeeService.create(req, principal.getId(), principal.getUsername(),
                principal.getRole(), HrmControllerSupport.getClientIp(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(data, "Tạo hồ sơ nhân sự thành công"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<EmployeeResponse>>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String nationalId,
            @RequestParam(required = false) EmploymentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                employeeService.search(keyword, nationalId, status, HrmControllerSupport.pageable(page, size)),
                "Tra cứu thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> detail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(employeeService.getDetail(id), "Lấy hồ sơ thành công"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeResponse>> update(@PathVariable Long id,
                                                                @Valid @RequestBody EmployeeUpdateRequest req,
                                                                @AuthenticationPrincipal BlueMoonPrincipal principal,
                                                                HttpServletRequest request) {
        EmployeeResponse data = employeeService.update(id, req, principal.getId(), principal.getUsername(),
                principal.getRole(), HrmControllerSupport.getClientIp(request));
        return ResponseEntity.ok(ApiResponse.success(data, "Cập nhật hồ sơ nhân sự thành công"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id,
                                                    @AuthenticationPrincipal BlueMoonPrincipal principal,
                                                    HttpServletRequest request) {
        employeeService.softDelete(id, principal.getId(), principal.getUsername(),
                principal.getRole(), HrmControllerSupport.getClientIp(request));
        return ResponseEntity.ok(ApiResponse.success(null, "Đã chuyển hồ sơ sang trạng thái RESIGNED"));
    }
}