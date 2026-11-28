package com.bluemoon.common.integration;

/**
 * Hook kiểm tra sự tồn tại của hồ sơ nhân sự
 * Dùng cho FR-HRM-003: liên kết tài khoản với hồ sơ nhân sự.
 *
 * <p>Module HRM (Sprint 2 / WBS 2.3.1) sẽ implement interface này.
 * Trong Sprint 1, một DefaultEmployeeExistenceChecker luôn trả true
 * được đăng ký làm bean fallback.</p>
 */
public interface EmployeeExistenceChecker {

    /**
     * Kiểm tra hồ sơ nhân sự có tồn tại không.
     *
     * @param employeeId ID nhân sự cần kiểm tra
     * @return true nếu tồn tại
     */
    boolean exists(Long employeeId);
}
