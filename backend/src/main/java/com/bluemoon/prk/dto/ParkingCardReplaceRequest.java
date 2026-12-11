package com.bluemoon.prk.dto;

import com.bluemoon.prk.entity.ParkingCardStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * EN: Input for replacing a lost or damaged parking card.
 * VI: Dữ liệu cấp lại thẻ xe bị mất hoặc hỏng.
 */
@Getter
@Setter
@NoArgsConstructor
public class ParkingCardReplaceRequest {

    // EN: Version of the OLD card.
    // VI: Phiên bản của thẻ CŨ.
    @NotNull(message = "Thiếu phiên bản dữ liệu thẻ cũ")
    @PositiveOrZero(message = "Phiên bản dữ liệu không được âm")
    private Long version;

    @NotBlank(message = "Số thẻ mới không được để trống")
    @Size(max = 50, message = "Số thẻ mới không được vượt quá 50 ký tự")
    private String newCardNumber;

    // EN: Requested final status for the old card: LOST or DISABLED.
    //     The service checks allowed transitions and replacement eligibility.
    // VI: Trạng thái thẻ cũ sau xử lý: LOST hoặc DISABLED.
    //     Service kiểm tra chuyển trạng thái và điều kiện cấp lại.
    @NotNull(message = "Vui lòng chọn trạng thái thẻ cũ")
    private ParkingCardStatus oldCardStatus;

    @Size(max = 500, message = "Lý do không được vượt quá 500 ký tự")
    private String reason;
}