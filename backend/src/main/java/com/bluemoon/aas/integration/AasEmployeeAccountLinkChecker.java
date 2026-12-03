package com.bluemoon.aas.integration;

import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.hrm.integration.EmployeeAccountLinkChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Cài đặt hook để HRM kiểm tra hồ sơ nhân sự đã gắn tài khoản chưa (BR-HRM-002).
 */
@Component
@RequiredArgsConstructor
public class AasEmployeeAccountLinkChecker implements EmployeeAccountLinkChecker {

    private final UserAccountRepository userAccountRepository;

    @Override
    public boolean hasLinkedAccount(Long employeeId) {
        return employeeId != null && userAccountRepository.existsByEmployeeId(employeeId);
    }
}
