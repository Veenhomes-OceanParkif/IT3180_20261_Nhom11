package com.bluemoon.hrm.controller;

import com.bluemoon.aas.security.BlueMoonPrincipal;
import com.bluemoon.common.exception.ApiResponse;
import com.bluemoon.hrm.dto.CatalogRequest;
import com.bluemoon.hrm.dto.CatalogResponse;
import com.bluemoon.hrm.service.CatalogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Danh mục bộ phận và chức danh (FR-HRM-004). Chỉ ADMIN. */
@RestController
@RequestMapping("/api/v1/hrm")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    @GetMapping("/departments")
    public ResponseEntity<ApiResponse<List<CatalogResponse>>> listDepartments() {
        return ResponseEntity.ok(ApiResponse.success(catalogService.listDepartments(), "Danh sách bộ phận"));
    }

    @PostMapping("/departments")
    public ResponseEntity<ApiResponse<CatalogResponse>> createDepartment(@Valid @RequestBody CatalogRequest req,
                                                                         @AuthenticationPrincipal BlueMoonPrincipal p,
                                                                         HttpServletRequest request) {
        CatalogResponse data = catalogService.createDepartment(req, p.getId(), p.getUsername(), p.getRole(),
                HrmControllerSupport.getClientIp(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(data, "Tạo bộ phận thành công"));
    }

    @PutMapping("/departments/{id}")
    public ResponseEntity<ApiResponse<CatalogResponse>> updateDepartment(@PathVariable Long id,
                                                                         @Valid @RequestBody CatalogRequest req,
                                                                         @AuthenticationPrincipal BlueMoonPrincipal p,
                                                                         HttpServletRequest request) {
        CatalogResponse data = catalogService.updateDepartment(id, req, p.getId(), p.getUsername(), p.getRole(),
                HrmControllerSupport.getClientIp(request));
        return ResponseEntity.ok(ApiResponse.success(data, "Cập nhật bộ phận thành công"));
    }

    @GetMapping("/job-positions")
    public ResponseEntity<ApiResponse<List<CatalogResponse>>> listJobPositions() {
        return ResponseEntity.ok(ApiResponse.success(catalogService.listJobPositions(), "Danh sách chức danh"));
    }

    @PostMapping("/job-positions")
    public ResponseEntity<ApiResponse<CatalogResponse>> createJobPosition(@Valid @RequestBody CatalogRequest req,
                                                                          @AuthenticationPrincipal BlueMoonPrincipal p,
                                                                          HttpServletRequest request) {
        CatalogResponse data = catalogService.createJobPosition(req, p.getId(), p.getUsername(), p.getRole(),
                HrmControllerSupport.getClientIp(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(data, "Tạo chức danh thành công"));
    }

    @PutMapping("/job-positions/{id}")
    public ResponseEntity<ApiResponse<CatalogResponse>> updateJobPosition(@PathVariable Long id,
                                                                          @Valid @RequestBody CatalogRequest req,
                                                                          @AuthenticationPrincipal BlueMoonPrincipal p,
                                                                          HttpServletRequest request) {
        CatalogResponse data = catalogService.updateJobPosition(id, req, p.getId(), p.getUsername(), p.getRole(),
                HrmControllerSupport.getClientIp(request));
        return ResponseEntity.ok(ApiResponse.success(data, "Cập nhật chức danh thành công"));
    }
}