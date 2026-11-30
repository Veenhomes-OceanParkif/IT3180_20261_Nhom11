package com.bluemoon.hrm.integration;

/**
 * Hook để HRM hỏi AAS: hồ sơ nhân sự đã gắn tài khoản đăng nhập chưa (BR-HRM-002).
 * HRM không được đọc bảng user_accounts. AAS cài đặt interface này bằng một bean.
 * Chưa có bean thì coi như chưa gắn tài khoản nào.
 */
public interface EmployeeAccountLinkChecker {

    boolean hasLinkedAccount(Long employeeId);
}