package com.bluemoon.prk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * EN: Input for rejecting a pending registration.
 * VI: Dữ liệu từ chối đăng ký đang chờ xử lý.
 */
@Getter
@Setter
@NoArgsConstructor
public class VehicleRegistrationRejectRequest {

    @NotNull(message = "Thiếu phiên bản dữ liệu đăng ký")
    @PositiveOrZero(message = "Phiên bản dữ liệu không được âm")
    private Long version;

    // EN: Required by UC-PRK-002.
    // VI: Bắt buộc theo UC-PRK-002.
    @NotBlank(message = "Vui lòng nhập lý do từ chối")
    @Size(max = 500, message = "Lý do không được vượt quá 500 ký tự")
    private String rejectionReason;
}