package com.bluemoon.common.audit;

/**
 * Danh mục action_type chuẩn cho AAS Sprint 1
 * FR-AAS-008, NFR-AUD-001
 */
public final class AuditActionType {

    private AuditActionType() {}

    // Xác thực
    public static final String LOGIN           = "LOGIN";
    public static final String LOGIN_FAILED    = "LOGIN_FAILED";
    public static final String LOGOUT          = "LOGOUT";

    // Mật khẩu
    public static final String PASSWORD_CHANGED = "PASSWORD_CHANGED";
    public static final String PASSWORD_RESET   = "PASSWORD_RESET";

    // Quản lý tài khoản
    public static final String ACCOUNT_CREATED   = "ACCOUNT_CREATED";
    public static final String ACCOUNT_UPDATED   = "ACCOUNT_UPDATED";
    public static final String ACCOUNT_DISABLED  = "ACCOUNT_DISABLED";
    public static final String ACCOUNT_ACTIVATED = "ACCOUNT_ACTIVATED";
    public static final String ACCOUNT_UNLOCKED  = "ACCOUNT_UNLOCKED";

    // Phân quyền
    public static final String ACCESS_DENIED = "ACCESS_DENIED";
}
