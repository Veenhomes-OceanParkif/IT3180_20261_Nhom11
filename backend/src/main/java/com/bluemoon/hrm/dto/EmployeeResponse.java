package com.bluemoon.hrm.dto;

import com.bluemoon.hrm.entity.EmploymentStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
public class EmployeeResponse {
    private final Long id;
    private final String employeeCode;
    private final String fullName;
    private final LocalDate dateOfBirth;
    /** Chỉ dạng che ****1234, không bao giờ trả CCCD đầy đủ. */
    private final String nationalId;
    private final String phone;
    private final String email;
    private final Long departmentId;
    private final String departmentName;
    private final Long jobPositionId;
    private final String jobPositionName;
    private final EmploymentStatus status;
    private final LocalDate hiredOn;
}