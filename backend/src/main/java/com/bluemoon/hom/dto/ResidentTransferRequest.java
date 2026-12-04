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

    /** Chủ hộ mới của hộ cũ nếu nhân khẩu đang là chủ hộ của hộ cũ. */
    private Long newHeadResidentId;

    /** Cán bộ xác nhận cho phép hộ cũ tạm ở trạng thái 'thiếu chủ hộ' khi chủ hộ chuyển hộ chưa có người thay (UC-HOM-004 LC1). */
    private boolean confirmWithoutNewHead;
}
