package com.bluemoon.hrm.service;

import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.hrm.dto.CatalogRequest;
import com.bluemoon.hrm.dto.CatalogResponse;
import com.bluemoon.hrm.entity.Department;
import com.bluemoon.hrm.entity.JobPosition;
import com.bluemoon.hrm.repository.DepartmentRepository;
import com.bluemoon.hrm.repository.JobPositionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Danh mục bộ phận và chức danh (FR-HRM-004). */
@Service
@RequiredArgsConstructor
public class CatalogService {

    private final DepartmentRepository departmentRepository;
    private final JobPositionRepository jobPositionRepository;
    private final AuditLogger auditLogger;

    @Transactional(readOnly = true)
    public List<CatalogResponse> listDepartments() {
        return departmentRepository.findAll().stream()
                .map(d -> toResponse(d.getId(), d.getCode(), d.getName())).toList();
    }

    @Transactional
    public CatalogResponse createDepartment(CatalogRequest req,
                                            Long actorId, String actorUsername, String actorRole, String clientIp) {
        String code = req.getCode().trim().toUpperCase();
        if (departmentRepository.existsByCode(code)) {
            throw BlueMoonException.conflict("Mã bộ phận '" + code + "' đã tồn tại");
        }
        Department d = new Department();
        d.setCode(code);
        d.setName(req.getName().trim());
        Department saved = departmentRepository.save(d);
        audit(actorId, actorUsername, actorRole, clientIp, HrmAudit.DEPARTMENT_CREATED,
                HrmAudit.TARGET_DEPARTMENT, saved.getId(), "Tạo bộ phận " + saved.getCode());
        return toResponse(saved.getId(), saved.getCode(), saved.getName());
    }

    @Transactional
    public CatalogResponse updateDepartment(Long id, CatalogRequest req,
                                            Long actorId, String actorUsername, String actorRole, String clientIp) {
        Department d = departmentRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy bộ phận với ID: " + id));
        String code = req.getCode().trim().toUpperCase();
        if (!d.getCode().equals(code) && departmentRepository.existsByCode(code)) {
            throw BlueMoonException.conflict("Mã bộ phận '" + code + "' đã tồn tại");
        }
        d.setCode(code);
        d.setName(req.getName().trim());
        Department saved = departmentRepository.save(d);
        audit(actorId, actorUsername, actorRole, clientIp, HrmAudit.DEPARTMENT_UPDATED,
                HrmAudit.TARGET_DEPARTMENT, saved.getId(), "Cập nhật bộ phận " + saved.getCode());
        return toResponse(saved.getId(), saved.getCode(), saved.getName());
    }

    @Transactional(readOnly = true)
    public List<CatalogResponse> listJobPositions() {
        return jobPositionRepository.findAll().stream()
                .map(p -> toResponse(p.getId(), p.getCode(), p.getName())).toList();
    }

    @Transactional
    public CatalogResponse createJobPosition(CatalogRequest req,
                                             Long actorId, String actorUsername, String actorRole, String clientIp) {
        String code = req.getCode().trim().toUpperCase();
        if (jobPositionRepository.existsByCode(code)) {
            throw BlueMoonException.conflict("Mã chức danh '" + code + "' đã tồn tại");
        }
        JobPosition p = new JobPosition();
        p.setCode(code);
        p.setName(req.getName().trim());
        JobPosition saved = jobPositionRepository.save(p);
        audit(actorId, actorUsername, actorRole, clientIp, HrmAudit.JOB_POSITION_CREATED,
                HrmAudit.TARGET_JOB_POSITION, saved.getId(), "Tạo chức danh " + saved.getCode());
        return toResponse(saved.getId(), saved.getCode(), saved.getName());
    }

    @Transactional
    public CatalogResponse updateJobPosition(Long id, CatalogRequest req,
                                             Long actorId, String actorUsername, String actorRole, String clientIp) {
        JobPosition p = jobPositionRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy chức danh với ID: " + id));
        String code = req.getCode().trim().toUpperCase();
        if (!p.getCode().equals(code) && jobPositionRepository.existsByCode(code)) {
            throw BlueMoonException.conflict("Mã chức danh '" + code + "' đã tồn tại");
        }
        p.setCode(code);
        p.setName(req.getName().trim());
        JobPosition saved = jobPositionRepository.save(p);
        audit(actorId, actorUsername, actorRole, clientIp, HrmAudit.JOB_POSITION_UPDATED,
                HrmAudit.TARGET_JOB_POSITION, saved.getId(), "Cập nhật chức danh " + saved.getCode());
        return toResponse(saved.getId(), saved.getCode(), saved.getName());
    }

    private static CatalogResponse toResponse(Long id, String code, String name) {
        return CatalogResponse.builder().id(id).code(code).name(name).build();
    }

    private void audit(Long actorId, String actorUsername, String actorRole, String clientIp,
                       String action, String targetType, Long targetId, String details) {
        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(action)
                .targetType(targetType)
                .targetId(String.valueOf(targetId))
                .details(details)
                .clientIp(clientIp)
                .build());
    }
}