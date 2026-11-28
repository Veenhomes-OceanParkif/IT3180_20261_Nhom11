package com.bluemoon.common.integration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Fallback implementation của EmployeeExistenceChecker
 * Sprint 1: Luôn trả true (HRM module chưa được triển khai)
 * Sprint 2+: Module HRM sẽ override bean này
 */
@Component
@ConditionalOnMissingBean(name = "hrmEmployeeExistenceChecker")
public class DefaultEmployeeExistenceChecker implements EmployeeExistenceChecker {

    @Override
    public boolean exists(Long employeeId) {
        // Sprint 1: chấp nhận mọi employeeId (HRM chưa có)
        // Sprint 2: thay bằng HTTP call hoặc module call đến HRM
        return true;
    }
}
