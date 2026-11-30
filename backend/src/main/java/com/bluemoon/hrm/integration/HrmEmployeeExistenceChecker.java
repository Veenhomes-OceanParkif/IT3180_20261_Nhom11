package com.bluemoon.hrm.integration;

import com.bluemoon.common.integration.EmployeeExistenceChecker;
import com.bluemoon.hrm.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Thay thế DefaultEmployeeExistenceChecker để AAS kiểm tra hồ sơ nhân sự thật (FR-HRM-003). */
@Component("hrmEmployeeExistenceChecker")
@RequiredArgsConstructor
public class HrmEmployeeExistenceChecker implements EmployeeExistenceChecker {

    private final EmployeeRepository employeeRepository;

    @Override
    public boolean exists(Long employeeId) {
        return employeeId != null && employeeRepository.existsById(employeeId);
    }
}