package com.bluemoon.hom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class ResidentTransferRequest {

    @NotNull(message = "Hộ gia đình đích không được để trống")
    private Long targetHouseholdId;

    @NotNull(message = "Ngày hiệu lực không được để trống")
    private LocalDate effectiveDate;

    @NotBlank(message = "Quan hệ với chủ hộ mới không được để trống")
    @Size(max = 50)
    private String relationshipToHead;

    @Size(max = 255)
    private String reason;

    /** Bắt buộc nếu nhân khẩu đang là chủ hộ của hộ cũ và hộ cũ vẫn còn thành viên ACTIVE khác. */
    private Long newHeadResidentId;
}
