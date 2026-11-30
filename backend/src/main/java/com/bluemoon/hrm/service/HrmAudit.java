package com.bluemoon.hrm.service;

/** Hằng số audit của HRM (AuditActionType chung chưa có mục HRM). */
public final class HrmAudit {

    private HrmAudit() {}

    public static final String EMPLOYEE_CREATED = "EMPLOYEE_CREATED";
    public static final String EMPLOYEE_UPDATED = "EMPLOYEE_UPDATED";
    public static final String EMPLOYEE_DELETED = "EMPLOYEE_DELETED";
    public static final String DEPARTMENT_CREATED = "DEPARTMENT_CREATED";
    public static final String DEPARTMENT_UPDATED = "DEPARTMENT_UPDATED";
    public static final String JOB_POSITION_CREATED = "JOB_POSITION_CREATED";
    public static final String JOB_POSITION_UPDATED = "JOB_POSITION_UPDATED";

    public static final String TARGET_DEPARTMENT = "DEPARTMENT";
    public static final String TARGET_JOB_POSITION = "JOB_POSITION";
}