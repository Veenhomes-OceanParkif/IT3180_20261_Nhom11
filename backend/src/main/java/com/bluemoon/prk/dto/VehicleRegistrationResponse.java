package com.bluemoon.prk.dto;

import com.bluemoon.prk.entity.RegistrationStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * EN: Registration information returned to authorized staff.
 * VI: Thông tin đăng ký trả về cho nhân viên có quyền.
 */
@Getter
@Builder
public class VehicleRegistrationResponse {

    private Long id;
    private Long version;

    private Long vehicleId;

    // EN: Apartment snapshot stored with the registration.
    // VI: Căn hộ được lưu cùng đăng ký.
    private Long unitId;

    private RegistrationStatus status;

    private Long submittedBy;

    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private String rejectionReason;

    // EN: Registration validity dates.
    // VI: Các ngày hiệu lực của đăng ký.
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;

    private Long cancelledBy;
    private LocalDateTime cancelledAt;
    private String cancellationReason;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}