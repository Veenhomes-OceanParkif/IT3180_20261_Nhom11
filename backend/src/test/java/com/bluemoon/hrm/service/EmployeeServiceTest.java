package com.bluemoon.hrm.service;

import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock EmployeeRepository employeeRepository;
    @Mock DepartmentRepository departmentRepository;
    @Mock JobPositionRepository jobPositionRepository;
    @Mock ObjectProvider<EmployeeAccountLinkChecker> linkCheckerProvider;
    @Mock AuditLogger auditLogger;

    private final NationalIdCrypto crypto = new NationalIdCrypto("test-aes-secret", "test-hmac-secret");
    private EmployeeService service;

    @BeforeEach
    void setUp() {
        service = new EmployeeService(employeeRepository, departmentRepository, jobPositionRepository,
                crypto, linkCheckerProvider, auditLogger);

        Department d = new Department();
        d.setId(1L);
        d.setCode("KT");
        d.setName("Kỹ thuật");
        JobPosition p = new JobPosition();
        p.setId(1L);
        p.setCode("NVKT");
        p.setName("Nhân viên kỹ thuật");
        lenient().when(departmentRepository.findById(1L)).thenReturn(Optional.of(d));
        lenient().when(jobPositionRepository.findById(1L)).thenReturn(Optional.of(p));
        lenient().when(employeeRepository.save(any(Employee.class))).thenAnswer(i -> {
            Employee e = i.getArgument(0);
            if (e.getId() == null) e.setId(7L);
            return e;
        });
    }

    private static EmployeeCreateRequest request() {
        EmployeeCreateRequest r = new EmployeeCreateRequest();
        r.setEmployeeCode("nv-0012");
        r.setFullName("Phạm Văn Cường");
        r.setDateOfBirth(LocalDate.of(1990, 3, 12));
        r.setNationalId("001090012345");
        r.setPhone("0987654321");
        r.setDepartmentId(1L);
        r.setJobPositionId(1L);
        return r;
    }

    private static Employee existing() {
        Employee e = new Employee();
        e.setId(7L);
        e.setEmployeeCode("NV-0012");
        e.setFullName("Phạm Văn Cường");
        e.setStatus(EmploymentStatus.WORKING);
        e.setDepartmentId(1L);
        e.setJobPositionId(1L);
        return e;
    }

    @Test
    void createStoresEncryptedCccdMasksResponseAndAudits() {
        EmployeeResponse res = service.create(request(), 1L, "admin", "ADMIN", "127.0.0.1");

        assertEquals("NV-0012", res.getEmployeeCode());
        assertEquals("****2345", res.getNationalId());
        assertEquals("Kỹ thuật", res.getDepartmentName());
        assertEquals(EmploymentStatus.WORKING, res.getStatus());

        ArgumentCaptor<Employee> saved = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).save(saved.capture());
        assertEquals(crypto.hash("001090012345"), saved.getValue().getNationalIdHash());
        assertEquals("001090012345", crypto.decrypt(saved.getValue().getNationalIdEnc()));

        ArgumentCaptor<AuditLogRequest> log = ArgumentCaptor.forClass(AuditLogRequest.class);
        verify(auditLogger).log(log.capture());
        assertEquals("EMPLOYEE_CREATED", log.getValue().getActionType());
        assertEquals("EMPLOYEE", log.getValue().getTargetType());
        assertFalse(log.getValue().getDetails().contains("001090012345"));
    }

    @Test
    void duplicateEmployeeCodeIsRejected() {
        when(employeeRepository.existsByEmployeeCode("NV-0012")).thenReturn(true);
        BlueMoonException ex = assertThrows(BlueMoonException.class,
                () -> service.create(request(), 1L, "admin", "ADMIN", "ip"));
        assertTrue(ex.getMessage().contains("NV-0012"));
        verify(employeeRepository, never()).save(any());
        verifyNoInteractions(auditLogger);
    }

    @Test
    void duplicateCccdIsRejected() {
        when(employeeRepository.existsByNationalIdHash(crypto.hash("001090012345"))).thenReturn(true);
        assertThrows(BlueMoonException.class,
                () -> service.create(request(), 1L, "admin", "ADMIN", "ip"));
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void invalidCccdFormatIsRejected() {
        EmployeeCreateRequest r = request();
        r.setNationalId("123");
        assertThrows(BlueMoonException.class, () -> service.create(r, 1L, "admin", "ADMIN", "ip"));
    }

    @Test
    void departmentMustExist() {
        when(departmentRepository.findById(1L)).thenReturn(Optional.empty());
        BlueMoonException ex = assertThrows(BlueMoonException.class,
                () -> service.create(request(), 1L, "admin", "ADMIN", "ip"));
        assertTrue(ex.getMessage().contains("Bộ phận"));
    }

    @Test
    void updateChangesOnlyGivenFields() {
        Employee e = existing();
        e.setPhone("0900000000");
        when(employeeRepository.findById(7L)).thenReturn(Optional.of(e));

        EmployeeUpdateRequest req = new EmployeeUpdateRequest();
        req.setStatus(EmploymentStatus.ON_LEAVE);
        service.update(7L, req, 1L, "admin", "ADMIN", "ip");

        assertEquals(EmploymentStatus.ON_LEAVE, e.getStatus());
        assertEquals("0900000000", e.getPhone());
        verify(auditLogger).log(any(AuditLogRequest.class));
    }

    @Test
    void softDeleteSetsResigned() {
        Employee e = existing();
        when(employeeRepository.findById(7L)).thenReturn(Optional.of(e));
        when(linkCheckerProvider.getIfAvailable()).thenReturn(null);

        service.softDelete(7L, 1L, "admin", "ADMIN", "ip");

        assertEquals(EmploymentStatus.RESIGNED, e.getStatus());
        verify(auditLogger).log(any(AuditLogRequest.class));
    }

    @Test
    void softDeleteBlockedWhenAccountLinked() {
        Employee e = existing();
        when(employeeRepository.findById(7L)).thenReturn(Optional.of(e));
        when(linkCheckerProvider.getIfAvailable()).thenReturn(id -> true);

        assertThrows(BlueMoonException.class, () -> service.softDelete(7L, 1L, "admin", "ADMIN", "ip"));
        assertEquals(EmploymentStatus.WORKING, e.getStatus());
        verifyNoInteractions(auditLogger);
    }

    @Test
    void unknownEmployeeIsNotFound() {
        when(employeeRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(BlueMoonException.class, () -> service.getDetail(999L));
    }
}