package com.bluemoon.prk.dto;

import com.bluemoon.prk.entity.ParkingCardStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * EN: Input for reporting loss or disabling a card.
 * VI: Dữ liệu báo mất hoặc vô hiệu hóa thẻ.
 */
@Getter
@Setter
@NoArgsConstructor
public class ParkingCardDisableRequest {

    @NotNull(message = "Thiếu phiên bản dữ liệu thẻ")
    @PositiveOrZero(message = "Phiên bản dữ liệu không được âm")
    private Long version;

    // EN: Only LOST or DISABLED is valid for this operation.
    //     The service must enforce this restriction.
    // VI: Thao tác này chỉ cho phép LOST hoặc DISABLED.
    //     Service phải kiểm tra giới hạn này.
    @NotNull(message = "Vui lòng chọn trạng thái thẻ")
    private ParkingCardStatus status;

    @Size(max = 500, message = "Lý do không được vượt quá 500 ký tự")
    private String reason;
}