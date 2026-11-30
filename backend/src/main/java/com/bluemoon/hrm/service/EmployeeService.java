package com.bluemoon.hrm.service;

import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.hrm.dto.EmployeeCreateRequest;
import com.bluemoon.hrm.dto.EmployeeResponse;
import com.bluemoon.hrm.dto.EmployeeUpdateRequest;
import com.bluemoon.hrm.entity.Department;
import com.bluemoon.hrm.entity.Employee;
import com.bluemoon.hrm.entity.EmploymentStatus;
import com.bluemoon.hrm.entity.JobPosition;
import com.bluemoon.hrm.integration.EmployeeAccountLinkChecker;
import com.bluemoon.hrm.repository.DepartmentRepository;
import com.bluemoon.hrm.repository.EmployeeRepository;
import com.bluemoon.hrm.repository.JobPositionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Nghiệp vụ quản lý hồ sơ nhân sự (UC-HRM-001). Chỉ ADMIN (BR-HRM-002). */
@Service
@RequiredArgsConstructor
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final JobPositionRepository jobPositionRepository;
    private final NationalIdCrypto nationalIdCrypto;
    private final ObjectProvider<EmployeeAccountLinkChecker> accountLinkChecker;
    private final AuditLogger auditLogger;

    @Transactional
    public EmployeeResponse create(EmployeeCreateRequest req,
                                   Long actorId, String actorUsername, String actorRole, String clientIp) {
        String code = req.getEmployeeCode().trim().toUpperCase();
        if (employeeRepository.existsByEmployeeCode(code)) {
            throw BlueMoonException.conflict("Mã nhân viên '" + code + "' đã tồn tại");
        }

        String nid = nationalIdCrypto.normalize(req.getNationalId());
        NationalIdCrypto.Protected p = nationalIdCrypto.protect(nid);
        if (employeeRepository.existsByNationalIdHash(p.hash())) {
            throw BlueMoonException.conflict("CCCD/CMND đã thuộc một hồ sơ nhân sự khác");
        }

        Department department = findDepartment(req.getDepartmentId());
        JobPosition jobPosition = findJobPosition(req.getJobPositionId());

        Employee e = new Employee();
        e.setEmployeeCode(code);
        e.setFullName(req.getFullName().trim());
        e.setDateOfBirth(req.getDateOfBirth());
        e.setNationalIdEnc(p.cipher());
        e.setNationalIdHash(p.hash());
        e.setNationalIdLast4(p.last4());
        e.setPhone(req.getPhone());
        e.setEmail(blankToNull(req.getEmail()));
        e.setDepartmentId(department.getId());
        e.setJobPositionId(jobPosition.getId());
        e.setStatus(req.getStatus() != null ? req.getStatus() : EmploymentStatus.WORKING);
        e.setHiredOn(req.getHiredOn());
        Employee saved = employeeRepository.save(e);

        audit(actorId, actorUsername, actorRole, clientIp, HrmAudit.EMPLOYEE_CREATED, saved,
                "Tạo hồ sơ nhân sự " + saved.getEmployeeCode() + " - " + saved.getFullName());
        return toResponse(saved, department.getName(), jobPosition.getName());
    }

    @Transactional
    public EmployeeResponse update(Long id, EmployeeUpdateRequest req,
                                   Long actorId, String actorUsername, String actorRole, String clientIp) {
        Employee e = getOrThrow(id);

        if (req.getFullName() != null) {
            if (req.getFullName().isBlank()) {
                throw BlueMoonException.badRequest("Họ tên không được để trống");
            }
            e.setFullName(req.getFullName().trim());
        }
        if (req.getPhone() != null) e.setPhone(req.getPhone());
        if (req.getEmail() != null) e.setEmail(blankToNull(req.getEmail()));
        if (req.getDepartmentId() != null) e.setDepartmentId(findDepartment(req.getDepartmentId()).getId());
        if (req.getJobPositionId() != null) e.setJobPositionId(findJobPosition(req.getJobPositionId()).getId());
        if (req.getStatus() != null) e.setStatus(req.getStatus());
        if (req.getHiredOn() != null) e.setHiredOn(req.getHiredOn());
        Employee saved = employeeRepository.save(e);

        audit(actorId, actorUsername, actorRole, clientIp, HrmAudit.EMPLOYEE_UPDATED, saved,
                "Cập nhật hồ sơ nhân sự " + saved.getEmployeeCode() + ", trạng thái: " + saved.getStatus());
        return toResponse(saved);
    }

    /**
     * Xóa mềm: không xóa vật lý, chuyển sang RESIGNED. Hồ sơ đã gắn tài khoản thì chặn
     * và đề nghị đổi trạng thái qua cập nhật (UC-HRM-001, BR-HRM-002).
     */
    @Transactional
    public void softDelete(Long id, Long actorId, String actorUsername, String actorRole, String clientIp) {
        Employee e = getOrThrow(id);
        if (e.getStatus() == EmploymentStatus.RESIGNED) {
            throw BlueMoonException.badRequest("Hồ sơ đã ở trạng thái RESIGNED");
        }
        EmployeeAccountLinkChecker checker = accountLinkChecker.getIfAvailable();
        if (checker != null && checker.hasLinkedAccount(e.getId())) {
            throw BlueMoonException.conflict(
                    "Hồ sơ đã gắn với tài khoản đăng nhập, không thể xóa. Hãy cập nhật trạng thái sang RESIGNED");
        }
        e.setStatus(EmploymentStatus.RESIGNED);
        employeeRepository.save(e);

        audit(actorId, actorUsername, actorRole, clientIp, HrmAudit.EMPLOYEE_DELETED, e,
                "Xóa mềm hồ sơ nhân sự " + e.getEmployeeCode());
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getDetail(Long id) {
        return toResponse(getOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<EmployeeResponse> search(String keyword, String nationalId, EmploymentStatus status, Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : "%" + keyword.trim().toLowerCase() + "%";
        String hash = null;
        String nid = nationalIdCrypto.normalize(nationalId);
        if (nid != null) {
            hash = nationalIdCrypto.hash(nationalIdCrypto.requireValid(nid));
        }
        Map<Long, String> deptNames = departmentRepository.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName));
        Map<Long, String> posNames = jobPositionRepository.findAll().stream()
                .collect(Collectors.toMap(JobPosition::getId, JobPosition::getName));
        return employeeRepository.search(kw, hash, status, pageable)
                .map(e -> toResponse(e, deptNames.get(e.getDepartmentId()), posNames.get(e.getJobPositionId())));
    }

    private Employee getOrThrow(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy hồ sơ nhân sự với ID: " + id));
    }

    private Department findDepartment(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.badRequest("Bộ phận không tồn tại trong danh mục"));
    }

    private JobPosition findJobPosition(Long id) {
        return jobPositionRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.badRequest("Chức danh không tồn tại trong danh mục"));
    }

    private EmployeeResponse toResponse(Employee e) {
        String dept = departmentRepository.findById(e.getDepartmentId()).map(Department::getName).orElse(null);
        String pos = jobPositionRepository.findById(e.getJobPositionId()).map(JobPosition::getName).orElse(null);
        return toResponse(e, dept, pos);
    }

    private EmployeeResponse toResponse(Employee e, String departmentName, String jobPositionName) {
        return EmployeeResponse.builder()
                .id(e.getId())
                .employeeCode(e.getEmployeeCode())
                .fullName(e.getFullName())
                .dateOfBirth(e.getDateOfBirth())
                .nationalId(NationalIdCrypto.mask(e.getNationalIdLast4()))
                .phone(e.getPhone())
                .email(e.getEmail())
                .departmentId(e.getDepartmentId())
                .departmentName(departmentName)
                .jobPositionId(e.getJobPositionId())
                .jobPositionName(jobPositionName)
                .status(e.getStatus())
                .hiredOn(e.getHiredOn())
                .build();
    }

    private void audit(Long actorId, String actorUsername, String actorRole, String clientIp,
                       String action, Employee e, String details) {
        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(action)
                .targetType(AuditTargetType.EMPLOYEE)
                .targetId(String.valueOf(e.getId()))
                .details(details)
                .clientIp(clientIp)
                .build());
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}