package com.bluemoon.prk.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * EN: Historical vehicle details returned to authorized staff.
 * VI: Lịch sử thông tin phương tiện trả về cho nhân viên có quyền.
 */
@Getter
@Builder
public class VehicleDetailsHistoryResponse {

    private Long id;
    private Long vehicleId;

    // EN: Values preserved in this historical snapshot.
    // VI: Các giá trị được lưu trong bản chụp lịch sử này.
    private Long unitId;
    private String plateNumber;
    private String vehicleTypeCode;
    private String brand;
    private String color;

    // EN: Business-effective date versus actual recording time.
    // VI: Ngày hiệu lực nghiệp vụ và thời điểm ghi nhận thực tế.
    private LocalDate effectiveOn;
    private LocalDateTime recordedAt;

    private Long changedBy;
    private String changedByUsername;
    private String reason;
}