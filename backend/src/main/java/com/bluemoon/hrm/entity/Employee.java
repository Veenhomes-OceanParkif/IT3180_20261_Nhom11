package com.bluemoon.hrm.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Hồ sơ nhân sự cơ bản (UC-HRM-001). Không phải Resident. */
@Entity
@Table(name = "employees")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_code", nullable = false, unique = true, length = 20)
    private String employeeCode;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    /** CCCD mã hóa AES-GCM bởi NationalIdCrypto. Không lưu hoặc trả CCCD dạng rõ. */
    @Column(name = "national_id_enc", nullable = false, length = 128)
    private byte[] nationalIdEnc;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "national_id_hash", nullable = false, unique = true, length = 64)
    private String nationalIdHash;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "national_id_last4", length = 4)
    private String nationalIdLast4;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "phone", nullable = false, length = 10)
    private String phone;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "department_id", nullable = false)
    private Long departmentId;

    @Column(name = "job_position_id", nullable = false)
    private Long jobPositionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EmploymentStatus status = EmploymentStatus.WORKING;

    @Column(name = "hired_on")
    private LocalDate hiredOn;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}