package com.bluemoon.prk.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * EN: Input for cancelling a vehicle registration.
 * VI: Dữ liệu hủy đăng ký phương tiện.
 */
@Getter
@Setter
@NoArgsConstructor
public class VehicleRegistrationCancelRequest {

    @NotNull(message = "Thiếu phiên bản dữ liệu đăng ký")
    @PositiveOrZero(message = "Phiên bản dữ liệu không được âm")
    private Long version;

    // EN: Requested cancellation effective date.
    //     Mapping to effectiveTo follows the agreed date convention.
    // VI: Ngày yêu cầu hủy có hiệu lực.
    //     Ánh xạ sang effectiveTo theo quy ước ngày đã thống nhất.
    @NotNull(message = "Vui lòng nhập ngày hiệu lực")
    private LocalDate effectiveOn;

    // EN: Optional; the supplied SRS does not require a cancellation reason.
    // VI: Tùy chọn; SRS đã cung cấp không bắt buộc lý do hủy đăng ký.
    @Size(max = 500, message = "Lý do không được vượt quá 500 ký tự")
    private String cancellationReason;
}