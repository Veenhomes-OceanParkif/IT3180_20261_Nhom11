package com.bluemoon.prk.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * EN: Input for approving a pending vehicle registration.
 * VI: Dữ liệu phê duyệt đăng ký phương tiện đang chờ xử lý.
 */
@Getter
@Setter
@NoArgsConstructor
public class VehicleRegistrationApproveRequest {

    // EN: Expected registration version, not the vehicle version.
    // VI: Phiên bản đăng ký mong đợi, không phải phiên bản phương tiện.
    @NotNull(message = "Thiếu phiên bản dữ liệu đăng ký")
    @PositiveOrZero(message = "Phiên bản dữ liệu không được âm")
    private Long version;

    // EN: Approval effective date; date policy is checked by the service.
    // VI: Ngày phê duyệt có hiệu lực; service kiểm tra quy tắc về ngày.
    @NotNull(message = "Vui lòng nhập ngày hiệu lực")
    private LocalDate effectiveFrom;
}