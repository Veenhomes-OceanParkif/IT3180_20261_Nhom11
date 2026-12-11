package com.bluemoon.common.audit;

/**
 * Danh mục target_type chuẩn cho Audit Log
 */
public final class AuditTargetType {

    private AuditTargetType() {}

    public static final String USER_ACCOUNT = "USER_ACCOUNT";
    public static final String SYSTEM       = "SYSTEM";
    public static final String UNIT         = "UNIT";
    public static final String UNIT_PARTY   = "UNIT_PARTY";
    public static final String HOUSEHOLD    = "HOUSEHOLD";
    public static final String RESIDENT     = "RESIDENT";
    public static final String EMPLOYEE     = "EMPLOYEE";
    public static final String AUDIT_LOG    = "AUDIT_LOG";
    public static final String FEE_TYPE     = "FEE_TYPE";
    public static final String FEE_POLICY   = "FEE_POLICY";
    public static final String COLLECTION_PERIOD = "COLLECTION_PERIOD";
    public static final String HOUSEHOLD_CHARGE  = "HOUSEHOLD_CHARGE";
    public static final String PAYMENT_TRANSACTION = "PAYMENT_TRANSACTION";
    public static final String REPORT              = "REPORT";
}
