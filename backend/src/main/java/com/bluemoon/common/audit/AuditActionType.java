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

    // HOM – Căn hộ
    public static final String UNIT_CREATED     = "UNIT_CREATED";
    public static final String UNIT_UPDATED     = "UNIT_UPDATED";
    public static final String UNIT_DEACTIVATED = "UNIT_DEACTIVATED";

    // HOM – Chủ sở hữu / đại diện thuê
    public static final String UNIT_PARTY_CREATED = "UNIT_PARTY_CREATED";
    public static final String UNIT_PARTY_UPDATED = "UNIT_PARTY_UPDATED";

    // HOM – Hộ gia đình
    public static final String HOUSEHOLD_CREATED      = "HOUSEHOLD_CREATED";
    public static final String HOUSEHOLD_UPDATED      = "HOUSEHOLD_UPDATED";
    public static final String HOUSEHOLD_ENDED        = "HOUSEHOLD_ENDED";
    public static final String HOUSEHOLD_HEAD_CHANGED = "HOUSEHOLD_HEAD_CHANGED";

    // HOM – Nhân khẩu
    public static final String RESIDENT_CREATED     = "RESIDENT_CREATED";
    public static final String RESIDENT_UPDATED     = "RESIDENT_UPDATED";
    public static final String RESIDENT_MOVED_OUT   = "RESIDENT_MOVED_OUT";
    public static final String RESIDENT_DECEASED    = "RESIDENT_DECEASED";
    public static final String RESIDENT_TRANSFERRED = "RESIDENT_TRANSFERRED";

    // HOM – Tạm trú / tạm vắng
    public static final String TEMP_RESIDENCE_RECORDED = "TEMP_RESIDENCE_RECORDED";
    public static final String TEMP_ABSENCE_RECORDED   = "TEMP_ABSENCE_RECORDED";

    // HOM – Xuất dữ liệu
    public static final String HOM_EXPORTED = "HOM_EXPORTED";

    // AAS – Xuất nhật ký thao tác (UC-AAS-004 LC1)
    public static final String AUDIT_LOG_EXPORTED = "AUDIT_LOG_EXPORTED";

    // FIN – Loại khoản thu & Chính sách tính phí (UC-FIN-001, UC-FIN-002)
    public static final String FEE_TYPE_CREATED      = "FEE_TYPE_CREATED";
    public static final String FEE_TYPE_UPDATED      = "FEE_TYPE_UPDATED";
    public static final String FEE_TYPE_DEACTIVATED  = "FEE_TYPE_DEACTIVATED";
    public static final String POLICY_CREATED        = "POLICY_CREATED";
    public static final String POLICY_ENDED          = "POLICY_ENDED";

    // FIN – Kỳ thu / Đợt đóng góp (UC-FIN-003)
    public static final String COLLECTION_PERIOD_CREATED = "COLLECTION_PERIOD_CREATED";
    public static final String COLLECTION_PERIOD_OPENED  = "COLLECTION_PERIOD_OPENED";
    public static final String COLLECTION_PERIOD_CLOSED  = "COLLECTION_PERIOD_CLOSED";

    // FIN – Nghĩa vụ thu của hộ (UC-FIN-004)
    public static final String CHARGES_GENERATED         = "CHARGES_GENERATED";
    public static final String CHARGE_CANCELLED          = "CHARGE_CANCELLED";
    public static final String CHARGE_REGENERATED        = "CHARGE_REGENERATED";
    public static final String FIN_STATEMENT_EXPORTED    = "FIN_STATEMENT_EXPORTED"; // UC-FIN-008

    // FIN – Thanh toán & Hủy giao dịch (UC-FIN-005, UC-FIN-006)
    public static final String PAYMENT_RECORDED          = "PAYMENT_RECORDED";
    public static final String PAYMENT_VOIDED            = "PAYMENT_VOIDED";

    // REP – Báo cáo & Thống kê (UC-REP-001, UC-REP-003, UC-REP-004, BR-REP-002)
    public static final String REP_FEE_STATISTICS_EXPORTED  = "REP_FEE_STATISTICS_EXPORTED";
    public static final String REP_RESIDENT_REPORT_EXPORTED = "REP_RESIDENT_REPORT_EXPORTED";
    public static final String REP_REPORT_EXPORTED          = "REP_REPORT_EXPORTED"; // UC-REP-004
}
