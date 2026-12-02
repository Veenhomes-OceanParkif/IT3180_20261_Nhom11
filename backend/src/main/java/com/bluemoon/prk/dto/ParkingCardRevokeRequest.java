package com.bluemoon.prk.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * EN: Input for revoking an existing parking card.
 * VI: Dữ liệu thu hồi thẻ xe đã tồn tại.
 */
@Getter
@Setter
@NoArgsConstructor
public class ParkingCardRevokeRequest {

    // EN: Expected version of the card being revoked.
    // VI: Phiên bản mong đợi của thẻ cần thu hồi.
    @NotNull(message = "Thiếu phiên bản dữ liệu thẻ")
    @PositiveOrZero(message = "Phiên bản dữ liệu không được âm")
    private Long version;

    @Size(max = 500, message = "Lý do không được vượt quá 500 ký tự")
    private String reason;
}